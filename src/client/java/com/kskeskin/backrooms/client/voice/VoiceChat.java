package com.kskeskin.backrooms.client.voice;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.client.config.BackroomsConfig;
import com.kskeskin.backrooms.net.VoiceDownPayload;
import com.kskeskin.backrooms.net.VoiceUpPayload;

/**
 * Proximity voice chat (Kerem). Hold V to talk, or (setting) press V to switch the microphone on and off. Others hear
 * you fading with distance (gone at 48 blocks), from the side you stand on. In the Backrooms a speaker with low sanity
 * sounds crackly and broken: the lower, the worse. The dead can't talk: dying switches the microphone off.
 * <p>
 * Sound: 16 kHz mono, 20 ms frames, mu-law on the wire (16 kB/s while talking). One capture thread (microphone), one
 * mixing thread (all speakers into one stereo line); both outside Minecraft's sound engine.
 */
public final class VoiceChat {
	private static final int RATE = 16000, FRAME = 320;
	private static final AudioFormat MIC = new AudioFormat(RATE, 16, 1, true, false);
	private static final AudioFormat OUT = new AudioFormat(RATE, 16, 2, true, false);
	private static final double RANGE = 48.0;
	/** Frames a speaker needs buffered before playback (starts / restarts after a gap). */
	private static final int PREBUFFER = 3;

	public static KeyMapping talkKey;
	private static boolean toggledOn;
	private static volatile boolean transmitting;
	private static final ConcurrentLinkedQueue<byte[]> OUTGOING = new ConcurrentLinkedQueue<>();
	private static Thread captureThread, mixThread;
	private static volatile boolean running;
	private static volatile boolean micFailed;

	private static final class Speaker {
		final ArrayDeque<short[]> frames = new ArrayDeque<>();
		volatile float left, right;
		volatile float sanity = 20.0F;
		volatile boolean backrooms;
		boolean playing;
		long lastHeard;
		// distortion state
		float hold;
		int holdLeft;
		double ringPhase;
	}

	private static final Map<Integer, Speaker> SPEAKERS = new ConcurrentHashMap<>();
	private static final Random NOISE = new Random();

	private VoiceChat() {
	}

	public static void init() {
		talkKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.backrooms.voice", 86 /* V */,
				KeyMapping.Category.register(BackroomsMod.id("backrooms"))));
		ClientPlayNetworking.registerGlobalReceiver(VoiceDownPayload.TYPE, (payload, context) -> receive(payload));
	}

	/** Is our microphone sending right now (for the HUD dot)? */
	public static boolean transmitting() {
		return transmitting;
	}

	// ---------------------------------------------------------------- every tick (client thread)

	public static void tick(Minecraft client) {
		BackroomsConfig c = BackroomsConfig.get();
		boolean inWorld = client.player != null && client.level != null && client.getConnection() != null;
		if (!inWorld || !c.voiceEnabled) {
			transmitting = false;
			toggledOn = false;
			if (!c.voiceEnabled) stopThreads();
			SPEAKERS.clear();
			OUTGOING.clear();
			return;
		}
		startThreads();
		boolean alive = client.player.isAlive() && !client.player.isSpectator();
		if (c.voiceMode == BackroomsConfig.VoiceMode.TOGGLE) {
			while (talkKey.consumeClick()) toggledOn = !toggledOn;
		} else {
			while (talkKey.consumeClick()) {
				// hold mode: isDown() decides
			}
			toggledOn = false;
		}
		// the dead don't talk (Kerem): their microphone is switched off
		if (!alive) toggledOn = false;
		boolean want = alive && !micFailed && client.gui.screen() == null
				? (c.voiceMode == BackroomsConfig.VoiceMode.TOGGLE ? toggledOn : talkKey.isDown())
				: (alive && !micFailed && c.voiceMode == BackroomsConfig.VoiceMode.TOGGLE && toggledOn);
		transmitting = want;
		// send what the microphone gave since last tick, in one or two packets
		java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
		byte[] f;
		while ((f = OUTGOING.poll()) != null) {
			buf.write(f, 0, f.length);
			if (buf.size() >= FRAME * 4) {
				send(buf.toByteArray());
				buf.reset();
			}
		}
		if (buf.size() > 0) send(buf.toByteArray());

		// where everybody speaking stands: loudness and side
		float master = client.options.getFinalSoundSourceVolume(SoundSource.VOICE) * (float) c.voiceVolume;
		long now = System.currentTimeMillis();
		for (Iterator<Map.Entry<Integer, Speaker>> it = SPEAKERS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<Integer, Speaker> e = it.next();
			Speaker s = e.getValue();
			if (now - s.lastHeard > 5000) {
				it.remove();
				continue;
			}
			Entity who = client.level.getEntity(e.getKey());
			if (who == null) {
				s.left = s.right = 0.0F;
				continue;
			}
			Vec3 d = who.position().subtract(client.player.position());
			double dist = d.length();
			float g = (float) Math.pow(Math.max(0.0, 1.0 - dist / RANGE), 1.6) * master;
			// side: angle between where we look and where they are
			double yaw = Math.toRadians(client.player.getYRot());
			double fx = -Math.sin(yaw), fz = Math.cos(yaw);
			double rx = -fz, rz = fx;   // to the right
			double pan = dist < 0.5 ? 0.0 : (d.x * rx + d.z * rz) / Math.max(0.5, Math.sqrt(d.x * d.x + d.z * d.z));
			s.left = g * (float) Math.min(1.0, 1.0 - 0.6 * pan);
			s.right = g * (float) Math.min(1.0, 1.0 + 0.6 * pan);
		}
	}

	private static void send(byte[] data) {
		if (ClientPlayNetworking.canSend(VoiceUpPayload.TYPE)) ClientPlayNetworking.send(new VoiceUpPayload(data));
	}

	private static void receive(VoiceDownPayload p) {
		if (!BackroomsConfig.get().voiceEnabled) return;
		Speaker s = SPEAKERS.computeIfAbsent(p.speaker(), k -> new Speaker());
		s.sanity = p.sanity();
		s.backrooms = p.backrooms();
		s.lastHeard = System.currentTimeMillis();
		byte[] a = p.audio();
		synchronized (s.frames) {
			for (int off = 0; off + FRAME <= a.length; off += FRAME) {
				short[] frame = new short[FRAME];
				for (int i = 0; i < FRAME; i++) frame[i] = ulawDecode(a[off + i]);
				s.frames.add(frame);
			}
			// never let it lag behind: drop the oldest beyond 0.3 s
			while (s.frames.size() > 15) s.frames.poll();
		}
	}

	// ---------------------------------------------------------------- HUD

	public static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (!BackroomsConfig.get().voiceEnabled || client.player == null) return;
		if (transmitting) {
			g.fill(6, 6, 12, 12, 0xFFD02020);
			g.text(client.font, Component.translatable("backrooms.voice.talking"), 16, 5, 0xFFE0E0E0);
		} else if (micFailed) {
			g.text(client.font, Component.translatable("backrooms.voice.no_mic"), 6, 5, 0xFF909090);
		}
	}

	// ---------------------------------------------------------------- threads

	private static synchronized void startThreads() {
		if (running) return;
		running = true;
		captureThread = new Thread(VoiceChat::captureLoop, "Backrooms voice capture");
		captureThread.setDaemon(true);
		captureThread.start();
		mixThread = new Thread(VoiceChat::mixLoop, "Backrooms voice playback");
		mixThread.setDaemon(true);
		mixThread.start();
	}

	private static synchronized void stopThreads() {
		running = false;
		captureThread = null;
		mixThread = null;
	}

	/**
	 * The microphone is only opened while talking (and a few seconds after, so quick presses don't cut words);
	 * otherwise it stays closed (no "microphone in use" light all game long).
	 */
	private static void captureLoop() {
		TargetDataLine line = null;
		long lastTalk = 0;
		byte[] raw = new byte[FRAME * 2];
		while (running) {
			try {
				if (transmitting) lastTalk = System.currentTimeMillis();
				boolean want = System.currentTimeMillis() - lastTalk < 3000;
				if (!want) {
					if (line != null) {
						line.stop();
						line.close();
						line = null;
					}
					Thread.sleep(20);
					continue;
				}
				if (line == null) {
					line = AudioSystem.getTargetDataLine(MIC);
					line.open(MIC, FRAME * 2 * 4);
					line.start();
					micFailed = false;
				}
				int n = line.read(raw, 0, raw.length);
				if (n < raw.length || !transmitting) continue;
				float gain = (float) BackroomsConfig.get().micGain;
				byte[] enc = new byte[FRAME];
				for (int i = 0; i < FRAME; i++) {
					int v = (short) ((raw[2 * i] & 0xFF) | (raw[2 * i + 1] << 8));
					v = Math.max(-32768, Math.min(32767, (int) (v * gain)));
					enc[i] = ulawEncode((short) v);
				}
				OUTGOING.add(enc);
				com.kskeskin.backrooms.client.NoiseMeter.voice(com.kskeskin.backrooms.event.Voice.loudness(enc));
				while (OUTGOING.size() > 25) OUTGOING.poll();
			} catch (Exception e) {
				if (!micFailed) BackroomsMod.LOGGER.warn("Backrooms voice: no microphone ({})", e.toString());
				micFailed = true;
				if (line != null) {
					try {
						line.close();
					} catch (Exception ignored) {
					}
					line = null;
				}
				// try again in a while
				try {
					Thread.sleep(10000);
				} catch (InterruptedException ignored) {
				}
				micFailed = false;
				lastTalk = 0;
			}
		}
		if (line != null) {
			line.stop();
			line.close();
		}
	}

	private static void mixLoop() {
		SourceDataLine line = null;
		try {
			line = AudioSystem.getSourceDataLine(OUT);
			line.open(OUT, FRAME * 4 * 6);
			line.start();
			byte[] out = new byte[FRAME * 4];
			float[] l = new float[FRAME], r = new float[FRAME];
			while (running) {
				java.util.Arrays.fill(l, 0);
				java.util.Arrays.fill(r, 0);
				boolean any = false;
				for (Speaker s : SPEAKERS.values()) {
					short[] frame;
					synchronized (s.frames) {
						if (!s.playing && s.frames.size() >= PREBUFFER) s.playing = true;
						frame = s.playing ? s.frames.poll() : null;
						if (frame == null) s.playing = false;
					}
					if (frame == null || (s.left <= 0.001F && s.right <= 0.001F)) continue;
					any = true;
					float[] f = garble(s, frame);
					for (int i = 0; i < FRAME; i++) {
						l[i] += f[i] * s.left;
						r[i] += f[i] * s.right;
					}
				}
				if (!any && line.available() < line.getBufferSize() - FRAME * 4 * 2) {
					// enough queued already: no need to keep writing silence
					Thread.sleep(10);
					continue;
				}
				for (int i = 0; i < FRAME; i++) {
					int a = Math.max(-32768, Math.min(32767, (int) l[i]));
					int b = Math.max(-32768, Math.min(32767, (int) r[i]));
					out[4 * i] = (byte) a;
					out[4 * i + 1] = (byte) (a >> 8);
					out[4 * i + 2] = (byte) b;
					out[4 * i + 3] = (byte) (b >> 8);
				}
				line.write(out, 0, out.length);
			}
		} catch (Exception e) {
			BackroomsMod.LOGGER.warn("Backrooms voice: no sound output ({})", e.toString());
		} finally {
			if (line != null) {
				line.drain();
				line.stop();
				line.close();
			}
		}
	}

	/**
	 * Low sanity (Kerem): the voice comes through crackly and broken. Nothing above 70 %; below it, more and more:
	 * fewer bits, a lower sample rate, a buzzing ring, crackle, and bits dropping out.
	 */
	private static float[] garble(Speaker s, short[] frame) {
		float[] f = new float[FRAME];
		float k = s.backrooms ? Math.max(0.0F, Math.min(1.0F, (14.0F - s.sanity) / 14.0F)) : 0.0F;
		if (k <= 0.0F) {
			for (int i = 0; i < FRAME; i++) f[i] = frame[i];
			return f;
		}
		boolean drop = NOISE.nextFloat() < 0.25F * k;
		int hold = 1 + (int) (5 * k);
		int bits = 16 - (int) (10 * k);
		int step = 1 << (16 - bits);
		double ringHz = 40 + 60 * k;
		for (int i = 0; i < FRAME; i++) {
			if (--s.holdLeft <= 0) {
				s.holdLeft = hold;
				s.hold = frame[i];
			}
			float v = drop ? 0.0F : Math.round(s.hold / step) * step;
			s.ringPhase += 2 * Math.PI * ringHz / RATE;
			v = (float) (v * (1.0 - 0.6 * k + 0.6 * k * Math.sin(s.ringPhase)));
			// crackle: sparse sharp clicks and a hiss
			if (NOISE.nextFloat() < 0.01F * k) v += (NOISE.nextBoolean() ? 1 : -1) * 12000 * k;
			v += (float) NOISE.nextGaussian() * 900 * k;
			f[i] = v;
		}
		return f;
	}

	// ---------------------------------------------------------------- mu-law (G.711)

	private static byte ulawEncode(short sample) {
		int s = sample;
		int sign = (s >> 8) & 0x80;
		if (sign != 0) s = -s;
		if (s > 32635) s = 32635;
		s += 0x84;
		int exp = 7;
		for (int mask = 0x4000; (s & mask) == 0 && exp > 0; mask >>= 1) exp--;
		int mant = (s >> (exp + 3)) & 0x0F;
		return (byte) ~(sign | (exp << 4) | mant);
	}

	private static short ulawDecode(byte b) {
		int u = ~b & 0xFF;
		int sign = u & 0x80, exp = (u >> 4) & 0x07, mant = u & 0x0F;
		int s = ((mant << 3) + 0x84) << exp;
		s -= 0x84;
		return (short) (sign != 0 ? -s : s);
	}

	/** Unused: keeps the map type import honest for older compilers. */
	@SuppressWarnings("unused")
	private static final Map<Integer, Integer> NONE = new HashMap<>();
}
