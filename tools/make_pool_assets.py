"""Generate ceramic surfaces, fittings, lights and a seamless trickling-water loop."""
from pathlib import Path
import json
import random
import numpy as np
import soundfile as sf
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/backrooms"
rng = random.Random(701)


def write(path, obj):
    (root / path).write_text(json.dumps(obj, indent=2) + "\n", encoding="utf8")


def surface(name, color, step=8):
    im = Image.new("RGB", (32, 32))
    for x in range(32):
        for y in range(32):
            a, b = x % step, y % step
            delta = (-55 if min(a,b)==0 else 11 if min(a,b)==1 else -13 if max(a,b)==step-1 else 0)
            noise = rng.randint(-5, 5) + ((x//step*13 + y//step*7)%11-5)
            im.putpixel((x,y), tuple(max(0,min(255,v+noise+delta)) for v in color))
    d = ImageDraw.Draw(im)
    if name == "pool_grate":
        for i in range(2,32,4):
            d.rectangle((i,2,i+1,29),fill="#304d53")
            d.line((i+2,2,i+2,29),fill="#fcffff")
    if name == "pool_drain":
        for r,c in [(13,"#506977"),(12,"#d8e3e6"),(10,"#829aa3")]:
            d.ellipse((16-r,16-r,16+r,16+r),fill=c)
        for i in range(-2,3):
            for j in range(-2,3):
                if i*i+j*j<=5:
                    d.ellipse((15+i*4,15+j*4,17+i*4,17+j*4),fill="#1d3138")
    if "lamp" in name:
        for y in (5,14,23):
            d.rounded_rectangle((2,y,29,y+4),2,fill="#ff6c65" if "red" in name else "#ffffff")
    if "stain" in name:
        for _ in range(4):
            x,y = rng.randrange(32),rng.randrange(22)
            for _ in range(60):
                a,b=int(rng.gauss(x,4)),int(rng.gauss(y,3))
                c=rng.choice(["#65131b","#74151c","#8b1821","#561016"])
                d.line((a,b,a,b+rng.choice([0,1,2,3,10])),fill=c)
    im.save(root / f"textures/block/{name}.png")
    write(f"blockstates/{name}.json", {"variants":{"":{"model":"backrooms:block/"+name}}})
    write(f"models/block/{name}.json", {"parent":"minecraft:block/cube_all","textures":{"all":"backrooms:block/"+name}})
    write(f"items/{name}.json", {"model":{"type":"minecraft:model","model":"backrooms:block/"+name}})


for name,color,size in [
    ("tile",(216,232,229),8), ("mosaic",(106,181,200),4), ("stripe",(25,79,113),4),
    ("drain",(137,189,200),4), ("grate",(215,229,230),32), ("lamp",(175,195,201),32),
    ("red_lamp",(155,20,24),32), ("stain",(207,216,211),8), ("stain_dark",(152,169,171),8)]:
    surface("pool_"+name,color,size)

# A pedestal, hollow porcelain bowl, waste and a bent chrome tap.
parts = []
def box(lo, hi, material="bowl"):
    parts.append({"from":lo,"to":hi,"faces":{f:{"texture":"#"+material} for f in "up down north south east west".split()}})

box([5,0,5],[11,8,11])
box([1,8,1],[15,10,15])
box([0,10,0],[16,13,3])
box([0,10,13],[16,13,16])
for x in (0,14):
    box([x,10,3],[x+2,13,13])
box([7,10,7],[9,10.2,9],"metal")
box([7,13,1],[9,16,3],"metal")
box([7,15,3],[9,16,7],"metal")
write("models/block/pool_sink.json", {"textures":{"particle":"minecraft:block/quartz_block_side","bowl":"minecraft:block/quartz_block_side","metal":"minecraft:block/iron_block"},"elements":parts})
write("blockstates/pool_sink.json", {"variants":{f"facing={v}":{"model":"backrooms:block/pool_sink","y":i*90} for i,v in enumerate(("south","west","north","east"))}})
write("items/pool_sink.json", {"model":{"type":"minecraft:model","model":"backrooms:block/pool_sink"}})

# Periodic filtered noise with overlapping rising bubble resonances and short room reflections.
sr = 44100
n = 8*sr
randoms = np.random.default_rng(781)
freq = np.fft.rfftfreq(n,1/sr)
noise = np.fft.rfft(randoms.normal(size=n))
loop = np.fft.irfft(noise * (freq/(freq+450)) / (1+(freq/3300)**2)) * .32
t = np.arange(sr//9)/sr
for _ in range(1700):
    f = np.exp(randoms.uniform(np.log(310),np.log(4700)))
    burst = np.sin(2*np.pi*f*t*(1+t*randoms.uniform(.4,3))) * np.exp(-t*randoms.uniform(48,180))
    loop[(randoms.integers(n)+np.arange(len(t)))%n] += burst*randoms.uniform(.04,.35)
for frames, gain in [(925,.34),(1763,.24),(3541,.16),(8083,.11)]:
    loop += gain*np.roll(loop,frames)
sf.write(root/"sounds/pool_flow.ogg",loop*.92/np.max(np.abs(loop)),sr,subtype="VORBIS")
