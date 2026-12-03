package nl.carroautomotive.launcher.system

/** Minimale 24-bit BMP-encoder: het formaat dat fabrieksmenu's van headunits het vaakst accepteren. */
object Bmp {
    fun encode(argb: IntArray, w: Int, h: Int): ByteArray {
        val row = (w * 3 + 3) / 4 * 4
        val size = 54 + row * h
        val out = ByteArray(size)
        fun le32(o: Int, v: Int) { out[o] = v.toByte(); out[o + 1] = (v shr 8).toByte(); out[o + 2] = (v shr 16).toByte(); out[o + 3] = (v shr 24).toByte() }
        fun le16(o: Int, v: Int) { out[o] = v.toByte(); out[o + 1] = (v shr 8).toByte() }
        out[0] = 'B'.code.toByte(); out[1] = 'M'.code.toByte()
        le32(2, size); le32(10, 54); le32(14, 40); le32(18, w); le32(22, h)
        le16(26, 1); le16(28, 24); le32(34, row * h); le32(38, 2835); le32(42, 2835)
        for (y in 0 until h) {
            val src = (h - 1 - y) * w // BMP: onderste rij eerst
            var o = 54 + y * row
            for (x in 0 until w) {
                val c = argb[src + x]
                out[o] = c.toByte(); out[o + 1] = (c shr 8).toByte(); out[o + 2] = (c shr 16).toByte()
                o += 3
            }
        }
        return out
    }
}
