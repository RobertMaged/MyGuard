package com.rmsr.myguard.domain.usecase

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Clock
import java.time.Instant

class FormatDateTimeRelativelyTest {

    val timeStamps =
        """
           1650226154097
           1650303242280
           1650401689042
           1650857269275
           1653226280229
           1653226431849
           1658320912221
           1658445863960
           1658462328565
           1658541424413
           1659520805334
           1724470249002
           1724383849002
           1724211049002
           1723951849002
           1723865449002
        """.trimIndent().split('\n')

    @Test
    fun test() {
        // test with clock that is at Saturday, August 24, 2024 7:17:29.002 AM
        val fixedClock =
            Clock.fixed(
                Instant.ofEpochMilli(1724483849002),
                java.time.ZoneId.systemDefault()
            )

        val formatter = FormatDateTimeRelatively(fixedClock)

        val dates =
            timeStamps
                .map { it.toLong() }
                .map { formatter.fromEpochMilli(it) }

        val relativeDates =
            """
            Apr 22,
            Apr 22,
            Apr 22,
            Apr 22,
            May 22,
            May 22,
            Jul 22,
            Jul 22,
            Jul 22,
            Jul 22,
            Aug 22,
            6:30AM,
            Yesterday,
            Wed,
            Sun,
            17 Aug
        """.trimIndent().split(",\n")

        assertThat(dates).isEqualTo(relativeDates)
    }
}