#!/bin/bash
j=$(find ~/.gradle/caches/fabric-loom -name 'minecraft-clientonly-deobf-26.3.jar' | head -1)
c=$(find ~/.gradle/caches/fabric-loom -name 'minecraft-common-deobf-26.3.jar' | head -1)
F=$(find ~/.gradle/caches -name 'fabric-*.jar' | grep -v sources | tr '\n' ':')
CP="$j:$c:$F"
p() { echo "=== $1"; javap -p -cp "$CP" "$1" 2>&1 | grep -v "lambda\\$" | head -${2:-80}; }
g() { echo "=== $1 /$2/"; javap -p -cp "$CP" "$1" 2>&1 | grep -iE "$2" | head -60; }
echo "FABRIC JARS:"; echo "$F" | tr ':' '\n' | sed 's#.*/##' | grep -iE "render|object|lifecycle|entity" 
unzip -l "$j" | grep -iE "client/model/(HumanoidModel|player/|monster/zombie|ZombieModel)|renderer/entity/(Humanoid|Zombie|Mob|LivingEntity)Renderer|state/(Humanoid|Zombie|LivingEntity)RenderState" | awk '{print $4}'
p net.minecraft.client.renderer.fog.FogData
g net.minecraft.client.renderer.fog.FogRenderer "setupFog"
p net.minecraft.client.renderer.entity.HumanoidMobRenderer
p net.minecraft.client.renderer.entity.MobRenderer 30
g net.minecraft.client.renderer.entity.LivingEntityRenderer "LivingEntityRenderer\(|getTextureLocation|extractRenderState|createRenderState|setupRotations|addLayer"
g net.minecraft.client.renderer.entity.EntityRenderer "extractRenderState|createRenderState|shouldRender"
p net.minecraft.client.renderer.entity.state.HumanoidRenderState 60
g net.minecraft.client.renderer.entity.state.LivingEntityRenderState "public"
g net.minecraft.client.renderer.entity.state.EntityRenderState "public"
g net.minecraft.client.model.geom.ModelLayers "PLAYER|ZOMBIE\b|ZOMBIE;|ARMOR|SKELETON;"
for k in net.minecraft.client.model.HumanoidModel net.minecraft.client.model.player.PlayerModel net.minecraft.client.model.monster.zombie.ZombieModel net.minecraft.client.model.ZombieModel; do g $k "public|protected"; done
g net.minecraft.client.renderer.entity.EntityRenderers "register"
g net.minecraft.client.renderer.entity.EntityRendererProvider\$Context "public"
g net.minecraft.client.renderer.entity.ZombieRenderer "public|extends"
g net.minecraft.client.renderer.entity.AbstractZombieRenderer "public|protected|extends"
g net.minecraft.world.entity.EntityType\$Builder "public"
g net.minecraft.world.entity.PathfinderMob "public|protected"
g net.minecraft.world.entity.Mob "createMobAttributes|registerGoals|removeWhenFarAway|requiresCustomPersistence|setPersistenceRequired|checkDespawn|isPushable|serverAiStep|customServerAiStep|getNavigation|setNoAi|isNoAi|doHurtTarget|Mob\("
g net.minecraft.world.entity.LivingEntity "hurtServer|isPushable|doPush|pushEntities|canBeCollidedWith|travel\(|aiStep\(|isAffectedByPotions|canBeSeenAsEnemy|attackable|isInvulnerableTo|setSpeed|getSpeed|knockback|tick\(\)|isPickable|setYHeadRot|setYBodyRot|lookAt"
g net.minecraft.world.entity.Entity "void move\(|setPos\(|setYRot|setXRot|isInvulnerable|setInvulnerable|isPushable|push\(|setNoGravity|lookAt|playSound\(|isSilent|setSilent|getBbWidth|absSnapTo|snapTo|moveTo|teleportTo|discard|level\(\)|addAdditionalSaveData|readAdditionalSaveData|ValueOutput|ValueInput|isPersistenceRequired|getEyePosition|horizontalCollision|setOldPos|xo|yRotO"
g net.minecraft.world.entity.ai.attributes.Attributes "MOVEMENT_SPEED|FOLLOW_RANGE|STEP_HEIGHT|KNOCKBACK_RES|MAX_HEALTH|GRAVITY|SAFE_FALL"
g net.minecraft.world.entity.ai.attributes.AttributeSupplier\$Builder "public"
g net.minecraft.world.entity.monster.Monster "createMonsterAttributes|public"
g net.minecraft.world.entity.MobCategory "public static"
g net.minecraft.world.level.Level "playSound\(|getBrightness|getMaxLocalRawBrightness|getRawBrightness|getLightEmission"
g net.minecraft.world.level.BlockAndTintGetter "getBrightness|getRawBrightness"
g net.minecraft.world.level.LevelReader "getMaxLocalRawBrightness|getRawBrightness"
g net.minecraft.server.level.ServerLevel "addFreshEntity|getEntity\(|getAllEntities|getEntities\(|isLoaded|hasChunkAt|isPositionEntityTicking|areEntitiesLoaded|getChunkSource"
g net.minecraft.world.level.EntityGetter "getEntitiesOfClass"
for f in $(echo "$F" | tr ':' '\n' | grep -iE "object-builder|rendering-v1|lifecycle-events|entity-events"); do echo "--- $f"; unzip -l $f | awk '{print $4}' | grep -E "api/.*\.class$" | grep -iE "Attribute|EntityRenderer|ServerChunkEvents|ServerEntityEvents|ModelLayer|EntityModelLayer|FabricEntityType" ; done
g net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry "public"
g net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents "public"
g 'net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents$Load' "public"
g net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry "public"
g net.minecraft.world.entity.ai.goal.GoalSelector "public"
g net.minecraft.world.level.chunk.ChunkAccess "setBlockState"
g net.minecraft.world.entity.player.Player "isCreative|isSpectator"
g net.minecraft.sounds.SoundEvent "public static"
g net.minecraft.world.entity.Entity "SynchedEntityData|defineSynchedData|EntityDataAccessor"
g net.minecraft.network.syncher.SynchedEntityData\$Builder "public"
g net.minecraft.network.syncher.EntityDataSerializers "BOOLEAN"
