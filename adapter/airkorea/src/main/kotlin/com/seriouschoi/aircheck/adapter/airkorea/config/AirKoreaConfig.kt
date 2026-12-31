package com.seriouschoi.aircheck.adapter.airkorea.config

import com.seriouschoi.aircheck.adapter.airkorea.api.StationApi
import com.seriouschoi.aircheck.adapter.airkorea.api.AirKoreaApi
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

@Configuration
class AirKoreaConfig(
    @Value("\${airkorea.base-url}") private val baseUrl: String,
    @Value("\${airkorea.station-url}") private val stationUrl: String
) {

    @Bean
    fun airKoreaApi(): AirKoreaApi {
        val restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .defaultHeader("User-Agent", "AirCheckServer/1.0")
            .requestFactory(SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(CONNECT_TIMEOUT_MS)
                setReadTimeout(MEASURE_READ_TIMEOUT_MS)
            })
            .build()
        return HttpServiceProxyFactory
            .builderFor(RestClientAdapter.create(restClient))
            .build()
            .createClient(AirKoreaApi::class.java)
    }

    @Bean
    fun stationApi(): StationApi {
        val restClient = RestClient.builder()
            .baseUrl(stationUrl)
            .defaultHeader("User-Agent", "AirCheckServer/1.0")
            .requestFactory(SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(CONNECT_TIMEOUT_MS)
                setReadTimeout(STATION_READ_TIMEOUT_MS)
            })
            .build()
        return HttpServiceProxyFactory
            .builderFor(RestClientAdapter.create(restClient))
            .build()
            .createClient(StationApi::class.java)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val MEASURE_READ_TIMEOUT_MS = 30_000
        // 측정소 목록 API는 응답이 커서 더 기다린다
        const val STATION_READ_TIMEOUT_MS = 60_000
    }
}
