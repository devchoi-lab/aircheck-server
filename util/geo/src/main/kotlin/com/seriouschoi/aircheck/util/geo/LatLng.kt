package com.seriouschoi.aircheck.util.geo

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** 위경도 좌표 (도 단위) */
data class LatLng(val lat: Double, val lng: Double)

/** 두 좌표 사이의 거리 (km, 하버사인) */
fun LatLng.distanceKmTo(other: LatLng): Double {
    val dLat = Math.toRadians(other.lat - lat)
    val dLng = Math.toRadians(other.lng - lng)
    val h = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat)) * cos(Math.toRadians(other.lat)) * sin(dLng / 2).pow(2)
    return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
}

/** 지구 평균 반지름 (km, IUGG) */
private const val EARTH_RADIUS_KM = 6371.0088
