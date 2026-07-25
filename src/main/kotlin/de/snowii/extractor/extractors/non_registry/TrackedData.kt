package de.snowii.extractor.extractors.non_registry

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import de.snowii.extractor.Extractor
import net.minecraft.world.entity.Entity
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.MinecraftServer
import net.minecraft.world.entity.EntitySpawnReason

class TrackedData : Extractor.Extractor {
    override fun fileName(): String {
        return "tracked_data.json"
    }

    override fun extract(server: MinecraftServer): JsonElement {
        val world = server.overworld()
        val result = JsonObject()

        BuiltInRegistries.ENTITY_TYPE.forEach { entityType ->
            val entityInstance: Entity? = try {
                entityType.create(world, EntitySpawnReason.TRIGGERED)
            } catch (e: Exception) {
                null
            }

            if (entityInstance != null) {
                extractClassTrackedData(entityInstance.javaClass, result)
                entityInstance.discard()
            }
        }

        // EntityType.PLAYER uses createNothing (always returns null) because
        // Player is abstract. Player-specific tracked data fields (e.g.
        // PLAYER_MODE_CUSTOMIZATION_ID / DATA_PLAYER_MODE_CUSTOMISATION,
        // defined in Avatar) are never discovered by the loop above.
        // Explicitly walk the Player class hierarchy to capture these fields
        // for all versions (1.21 through 26.2).
        extractClassTrackedData(net.minecraft.world.entity.player.Player::class.java, result)

        return result
    }

    private fun extractClassTrackedData(startClass: Class<*>, result: JsonObject) {
        var currentClass: Class<*>? = startClass
        while (currentClass != null && Entity::class.java.isAssignableFrom(currentClass)) {
            for (field in currentClass.declaredFields) {
                if (field.type == EntityDataAccessor::class.java) {
                    try {
                        field.isAccessible = true
                        val trackedData = field.get(null) as EntityDataAccessor<*>
                        result.addProperty(field.name, trackedData.id)
                    } catch (e: Exception) {
                        // Field might not be static or initialized yet
                    }
                }
            }
            currentClass = currentClass.superclass
        }
    }
}
