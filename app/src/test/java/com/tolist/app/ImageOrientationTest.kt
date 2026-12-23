package com.tolist.app

import com.tolist.app.domain.ExifTransform
import com.tolist.app.domain.ImageOrientation
import org.junit.Assert.assertEquals
import org.junit.Test

/** EXIF orientation to transform mapping, checked without Android graphics. */
class ImageOrientationTest {
    @Test
    fun normalNeedsNoChange() {
        assertEquals(ExifTransform(0, false), ImageOrientation.transform(1))
    }

    @Test
    fun rotationsAreMapped() {
        assertEquals(ExifTransform(180, false), ImageOrientation.transform(3))
        assertEquals(ExifTransform(90, false), ImageOrientation.transform(6))
        assertEquals(ExifTransform(270, false), ImageOrientation.transform(8))
    }

    @Test
    fun mirroredOrientationsAreMapped() {
        assertEquals(ExifTransform(0, true), ImageOrientation.transform(2))
        assertEquals(ExifTransform(180, true), ImageOrientation.transform(4))
        assertEquals(ExifTransform(90, true), ImageOrientation.transform(5))
        assertEquals(ExifTransform(270, true), ImageOrientation.transform(7))
    }

    @Test
    fun everyKnownOrientationIsDistinctAndUprightWhereNeeded() {
        val transforms = (1..8).map { ImageOrientation.transform(it) }
        assertEquals("each EXIF value has its own transform", 8, transforms.toSet().size)
        assertEquals(ExifTransform(0, false), transforms.first())
        transforms.drop(1).forEach { transform ->
            assertEquals("a rotation is a multiple of 90", 0, transform.rotation % 90)
        }
    }

    @Test
    fun unknownOrientationIsLeftAlone() {
        assertEquals(ExifTransform(0, false), ImageOrientation.transform(0))
        assertEquals(ExifTransform(0, false), ImageOrientation.transform(99))
    }
}
