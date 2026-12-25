package com.seriouschoi.aircheck.util.geo

// 후보끼리 비교할 때도 하버사인([distanceKmTo])을 쓴다.
// 경도에 cos(위도)를 곱한 근사 거리는 삼각함수를 덜 쓰지만, 하버사인으로도
// 법정동 5,067개 중 최근접 찾기가 약 0.07ms라 (#220에서 측정) 근사할 이유가 없다.
// 후보가 수십만 개로 늘면 그때 근사 계산이나 공간 색인을 넣는다.

/** [target]에 가장 가까운 항목. 비어 있으면 null */
fun <T> Iterable<T>.nearestTo(target: LatLng, latLngOf: (T) -> LatLng): T? =
    minByOrNull { latLngOf(it).distanceKmTo(target) }

/** [target]에 가까운 순서로 정렬한 목록 */
fun <T> Iterable<T>.sortedByDistanceTo(target: LatLng, latLngOf: (T) -> LatLng): List<T> =
    sortedBy { latLngOf(it).distanceKmTo(target) }
