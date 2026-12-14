package com.seriouschoi.aircheck.adapter.persistence

import org.springframework.data.jpa.repository.JpaRepository

interface ServiceVersionRepository : JpaRepository<ServiceVersionEntity, OsType> {
    fun findByOsType(osType: OsType): ServiceVersionEntity?
}
