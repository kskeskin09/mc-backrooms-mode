#!/bin/bash
j=$(find ~/.gradle/caches/fabric-loom -name 'minecraft-clientonly-deobf-26.3.jar' | head -1)
c=$(find ~/.gradle/caches/fabric-loom -name 'minecraft-common-deobf-26.3.jar' | head -1)
F=$(find ~/.gradle/caches -name 'fabric-*.jar' | grep -v sources | tr '\n' ':')
CP="$j:$c:$F"
g() { echo "=== $1 /$2/"; javap -p -cp "$CP" "$1" 2>&1 | grep -iE "$2" | head -60; }
g net.minecraft.world.entity.LivingEntity "walkAnimation|calculateEntityAnimation|updateWalkAnimation|isAlwaysTicking|removeWhenFarAway|shouldDropLoot|getAmbientSound|getHurtSound|getDeathSound|playStepSound|canBreatheUnderwater|isSensitiveToWater"
g net.minecraft.world.entity.WalkAnimationState "public"
g net.minecraft.world.entity.Entity "shouldBeSaved|isAlwaysTicking|isAttackable|skipAttackInteraction|canBeHitBy|isPickable|getDefaultGravity|tick\(\)|baseTick|playStepSound|makeStuckInBlock|onGround|setOnGround|blocksBuilding|isColliding|canCollideWith|canBeCollidedWith|setDeltaMovement\(|getDeltaMovement|setRemoved|RemovalReason|isRemoved|getRemovalReason|getYRot\(\)|position\(\)|blockPosition|distanceTo"
g net.minecraft.world.entity.Mob "isPersistenceRequired|setTarget|getTarget|getMaxHeadYRot|getHeadRotSpeed|lookControl|getLookControl|playAmbientSound|getAmbientSoundInterval|isWithinMeleeAttackRange"
g net.minecraft.client.renderer.entity.EntityRenderers "PROVIDERS|createEntityRenderers"
g net.minecraft.client.renderer.fog.environment.FogEnvironment "public|abstract"
g net.minecraft.client.multiplayer.ClientLevel "dimension\(\)"
g net.minecraft.world.entity.EntityAttachment "public static"
