package com.saiful.vipremote.webrtc

import com.saiful.vipremote.data.model.RemoteCommandType
import com.saiful.vipremote.data.model.RemoteControlCommand

/**
 * Lightweight, allocation-safe wire codec for approved remote control commands
 * sent over WebRTC DataChannel. Pure Kotlin so it runs identically on Android and JVM tests.
 */
object RemoteCommandCodec {
    fun encode(command: RemoteControlCommand): String {
        val sx = command.startXNorm.coerceIn(0f, 1f)
        val sy = command.startYNorm.coerceIn(0f, 1f)
        val ex = command.endXNorm.coerceIn(0f, 1f)
        val ey = command.endYNorm.coerceIn(0f, 1f)
        val dur = command.durationMs.coerceIn(100L, 1500L)
        return """{"type":"${command.type.name}","sx":$sx,"sy":$sy,"ex":$ex,"ey":$ey,"dur":$dur}"""
    }

    fun decode(raw: String): RemoteControlCommand? {
        return try {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null

            val fields = mutableMapOf<String, String>()
            val body = trimmed.substring(1, trimmed.length - 1).trim()
            if (body.isEmpty()) return null

            for (entry in body.split(",")) {
                val colonIdx = entry.indexOf(':')
                if (colonIdx <= 0) continue
                val key = entry.substring(0, colonIdx).trim().removeSurrounding("\"")
                val value = entry.substring(colonIdx + 1).trim().removeSurrounding("\"")
                fields[key] = value
            }

            val typeName = fields["type"] ?: return null
            val type = RemoteCommandType.entries.firstOrNull { it.name == typeName } ?: return null
            val sx = (fields["sx"]?.toFloatOrNull() ?: 0f).coerceIn(0f, 1f)
            val sy = (fields["sy"]?.toFloatOrNull() ?: 0f).coerceIn(0f, 1f)
            val ex = (fields["ex"]?.toFloatOrNull() ?: sx).coerceIn(0f, 1f)
            val ey = (fields["ey"]?.toFloatOrNull() ?: sy).coerceIn(0f, 1f)
            val dur = (fields["dur"]?.toLongOrNull() ?: 180L).coerceIn(100L, 1500L)

            RemoteControlCommand(
                type = type,
                startXNorm = sx,
                startYNorm = sy,
                endXNorm = ex,
                endYNorm = ey,
                durationMs = dur
            )
        } catch (_: Exception) {
            null
        }
    }
}
