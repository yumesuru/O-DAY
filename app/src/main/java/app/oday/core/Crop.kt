package app.oday.core

/**
 * 사진을 2:1 카드로 자를 때의 계산. 위치(0~1)는 틀이 움직일 수 있는 범위 안에서의 자리고,
 * 확대(1 이상)할수록 틀이 작아진다.
 */
object Crop {
    const val MAX_ZOOM = 5f

    /** 사진 전체 대비 틀의 (폭, 높이) 비율. 확대 1이면 사진 안에 들어가는 가장 큰 2:1 틀이다. */
    fun frame(photoAspect: Float, zoom: Float): Pair<Float, Float> {
        val z = zoom.coerceIn(1f, MAX_ZOOM)
        val fw = if (photoAspect >= 2f) 2f / photoAspect else 1f
        val fh = if (photoAspect >= 2f) 1f else photoAspect / 2f
        return Pair(fw / z, fh / z)
    }

    /** 위치값에서 틀의 가운데(사진 대비 0~1). */
    fun center(pos: Float, frac: Float): Float = pos.coerceIn(0f, 1f) * (1f - frac) + frac / 2f

    /** 틀의 가운데에서 위치값을 만든다. 틀이 사진을 꽉 채우면 움직일 수 없어 0.5. */
    fun posFor(center: Float, frac: Float): Float =
        if (frac >= 1f - 1e-4f) 0.5f else ((center - frac / 2f) / (1f - frac)).coerceIn(0f, 1f)
}
