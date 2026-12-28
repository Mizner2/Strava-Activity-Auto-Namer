// app/src/main/java/com/example/stravaautonamer/domain/GpxParser.kt
package com.example.stravaautonamer.domain

import java.io.InputStream
import java.time.Instant
import java.time.OffsetDateTime
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

data class GpxTrack(val name: String?, val points: List<GeoPoint>, val startTime: Instant?)

object GpxParser {
    fun parse(input: InputStream): GpxTrack {
        var name: String? = null
        var startTime: Instant? = null
        val points = mutableListOf<GeoPoint>()

        val handler = object : DefaultHandler() {
            private var inTrack = false
            private var inPoint = false
            private val text = StringBuilder()

            override fun startElement(uri: String?, local: String?, qName: String?, attrs: Attributes) {
                text.setLength(0)
                when (tag(local, qName)) {
                    "trk" -> inTrack = true
                    "trkpt" -> {
                        inPoint = true
                        val lat = attrs.getValue("lat")?.toDoubleOrNull()
                        val lng = attrs.getValue("lon")?.toDoubleOrNull()
                        if (lat != null && lng != null) points += GeoPoint(lat, lng)
                    }
                }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
                text.append(ch, start, length)
            }

            override fun endElement(uri: String?, local: String?, qName: String?) {
                when (tag(local, qName)) {
                    "name" -> if (inTrack && !inPoint && name == null) name = text.toString().trim()
                    "time" -> if (inPoint && startTime == null) {
                        startTime = runCatching {
                            OffsetDateTime.parse(text.toString().trim()).toInstant()
                        }.getOrNull()
                    }
                    "trkpt" -> inPoint = false
                    "trk" -> inTrack = false
                }
            }

            private fun tag(local: String?, qName: String?) =
                (qName?.takeIf { it.isNotEmpty() } ?: local.orEmpty()).substringAfter(':')
        }
        SAXParserFactory.newInstance().newSAXParser().parse(input, handler)
        return GpxTrack(name, points, startTime)
    }

    /** The same GPX text with the track's name replaced. */
    fun withName(xml: String, newName: String): String {
        val track = Regex("<trk[\\s>]").find(xml)?.range?.first ?: return xml
        val segment = xml.indexOf("<trkseg", track).let { if (it < 0) xml.length else it }
        val escaped = newName.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val element = "<name>$escaped</name>"
        val old = Regex("<name>[\\s\\S]*?</name>|<name\\s*/>").find(xml, track)
        return if (old != null && old.range.first < segment) {
            xml.replaceRange(old.range, element)
        } else {
            val afterTag = xml.indexOf('>', track) + 1
            xml.substring(0, afterTag) + element + xml.substring(afterTag)
        }
    }
}
