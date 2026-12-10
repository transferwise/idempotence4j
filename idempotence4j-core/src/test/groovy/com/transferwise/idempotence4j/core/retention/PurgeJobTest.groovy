package com.transferwise.idempotence4j.core.retention

import com.transferwise.idempotence4j.core.ActionRepository
import com.transferwise.idempotence4j.core.ClockKeeper
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Unroll

import java.time.Clock
import java.time.Instant
import java.time.Period

import static java.time.ZoneOffset.UTC

class PurgeJobTest extends Specification {
    def repository = Mock(ActionRepository)
    def configuration = new RetentionPolicy.PurgeJobConfiguration("0 1 1 * * ?", 10)
    def retentionPeriod = Period.of(0,0,10)

    @Subject
    def purgeJob = new PurgeJob(repository, configuration, retentionPeriod)

    def "should submit correctly calculate deletion cutoff date and submit removal request"() {
        setup:
            ClockKeeper.set(Clock.fixed(Instant.parse("2019-11-20T12:00:00Z"), UTC))
        when:
            purgeJob.execute(null, null)
        then:
            1 * repository.deleteOlderThan(Instant.parse("2019-11-10T00:00:00Z"), configuration.getBatchSize())
        cleanup:
            ClockKeeper.set(Clock.systemDefaultZone())
    }

    @Unroll
    def "should subtract the complete retention period #period from #now"() {
        given:
            ClockKeeper.set(Clock.fixed(Instant.parse(now), UTC))
            def job = new PurgeJob(repository, configuration, Period.parse(period))
        when:
            job.execute(null, null)
        then:
            1 * repository.deleteOlderThan(Instant.parse(expected), configuration.getBatchSize())
        cleanup:
            ClockKeeper.set(Clock.systemDefaultZone())
        where:
            now                    | period    || expected
            "2026-06-15T12:00:00Z" | "P1M"     || "2026-05-15T00:00:00Z"
            "2026-06-15T12:00:00Z" | "P1Y"     || "2025-06-15T00:00:00Z"
            "2026-06-15T12:00:00Z" | "P1Y2M3D" || "2025-04-12T00:00:00Z"
            "2024-03-31T12:00:00Z" | "P1M"     || "2024-02-29T00:00:00Z"
            "2024-02-29T12:00:00Z" | "P1Y"     || "2023-02-28T00:00:00Z"
    }
}
