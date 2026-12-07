package com.dragsense.ai.core.model

/** Compact text form of a drag path for local storage: "t,x,y;t,x,y". */
object PathCodec {
    fun encode(path: List<DragSample>): String =
        path.joinToString(";") { "${it.timeMs},${it.x},${it.y}" }

    fun decode(text: String): List<DragSample> =
        text.split(';').mapNotNull { part ->
            val f = part.split(',')
            if (f.size != 3) return@mapNotNull null
            val t = f[0].toIntOrNull() ?: return@mapNotNull null
            val x = f[1].toFloatOrNull() ?: return@mapNotNull null
            val y = f[2].toFloatOrNull() ?: return@mapNotNull null
            DragSample(t, x, y)
        }
}
