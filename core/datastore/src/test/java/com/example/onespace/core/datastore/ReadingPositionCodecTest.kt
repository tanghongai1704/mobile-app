package com.example.onespace.core.datastore

import com.example.onespace.domain.session.repository.ReadingPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingPositionCodecTest {

    @Test fun roundTripsPositionsPerArticle() {
        val stored = ReadingPositionCodec.withPosition(
            emptySet(), "n1", ReadingPosition(index = 7, offset = 120)
        )
        assertEquals(mapOf("n1" to ReadingPosition(7, 120)), ReadingPositionCodec.decode(stored))

        val second = ReadingPositionCodec.withPosition(stored, "n2", ReadingPosition(0, 48))
        assertEquals(
            mapOf("n1" to ReadingPosition(7, 120), "n2" to ReadingPosition(0, 48)),
            ReadingPositionCodec.decode(second)
        )
    }

    @Test fun replacesTheSameArticle() {
        val old = ReadingPositionCodec.withPosition(emptySet(), "n1", ReadingPosition(2, 10))
        val new = ReadingPositionCodec.withPosition(old, "n1", ReadingPosition(9, 300))
        assertEquals(mapOf("n1" to ReadingPosition(9, 300)), ReadingPositionCodec.decode(new))
        assertEquals(1, new.size)
    }

    @Test fun ignoresMalformedEntriesAndNegativeValues() {
        val decoded = ReadingPositionCodec.decode(
            setOf("broken", "n1|x|2", "n2|-4|-9", "n3|5|20")
        )
        assertEquals(2, decoded.size)
        assertEquals(ReadingPosition(0, 0), decoded["n2"])
        assertEquals(ReadingPosition(5, 20), decoded["n3"])
        assertTrue(ReadingPositionCodec.decode(setOf("")).isEmpty())
    }
}
