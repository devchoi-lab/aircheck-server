package com.seriouschoi.aircheck

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableScheduling
class AircheckServerApplication

// 스프링 부트 시작 코드의 표준 모양이다. 시작할 때 한 번만 복사된다 (#240)
@Suppress("SpreadOperator")
fun main(args: Array<String>) {
    runApplication<AircheckServerApplication>(*args)
}
