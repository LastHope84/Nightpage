package com.example.nightpage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleParsersTest {
    @Test
    fun parsesTheLatestEpicPicture() {
        val raw = """
            [
              {
                "date": "2026-12-20 12:34:56",
                "image": "epic_1b_20261220123456",
                "caption": "Earth from L1"
              }
            ]
        """.trimIndent()
        val picture = parseEpicJson(raw)
        assertNotNull(picture)
        picture!!
        assertEquals("2026-12-20 12:34:56", picture.dateUtc)
        assertEquals(
            "https://epic.gsfc.nasa.gov/archive/natural/2026/12/20/jpg/epic_1b_20261220123456.jpg",
            picture.imageUrl
        )
        assertNull(parseEpicJson("{}"))
        assertNull(parseEpicJson("[]"))
    }

    @Test
    fun parsesTheNoaaKpIndex() {
        val raw = """
            [["time_tag","Kp","a_running","station_count"],
             ["2026-12-20 18:00:00","3.33","10","8"],
             ["2026-12-20 21:00:00","4.00","15","8"]]
        """.trimIndent()
        val samples = parseKpJson(raw)
        assertEquals(2, samples.size)
        assertEquals(3.33, samples[0].kp, 1e-9)
        assertEquals(4.0, samples[1].kp, 1e-9)
        assertEquals("2026-12-20 21:00:00", samples[1].timeTag)
        assertTrue(parseKpJson("not json").isEmpty())
    }

    @Test
    fun parsesUpcomingLaunches() {
        val raw = """
            {"results":[
              {"name":"Falcon 9 | Test Flight","net":"2026-12-22T03:15:00Z",
               "status":{"name":"Go for Launch"},
               "launch_service_provider":{"name":"SpaceX"},
               "pad":{"name":"SLC-40","location":{"name":"Cape Canaveral"}}}
            ]}
        """.trimIndent()
        val launches = parseLaunchesJson(raw)
        assertEquals(1, launches.size)
        val launch = launches.single()
        assertEquals("Falcon 9 | Test Flight", launch.name)
        assertEquals("SpaceX", launch.provider)
        assertEquals("SLC-40", launch.pad)
        assertEquals("Cape Canaveral", launch.location)
        assertEquals("Go for Launch", launch.status)
        assertEquals("2026-12-22T03:15:00Z", launch.net)
        assertTrue(parseLaunchesJson("{\"results\":[]}").isEmpty())
    }

    @Test
    fun parsesCloseApproaches() {
        val raw = """
            {"fields":["des","orbit_id","jd","cd","dist","dist_min","dist_max","v_rel","v_inf","t_sigma_f","h"],
             "data":[["2026 YP","3","2461401.92","2026-Dec-27 10:05","0.00363","0.00361","0.00364","2.32","1.98","00:08","29.4"]]}
        """.trimIndent()
        val approaches = parseCadJson(raw)
        assertEquals(1, approaches.size)
        val approach = approaches.single()
        assertEquals("2026 YP", approach.name)
        assertEquals("2026-Dec-27 10:05", approach.dateUtc)
        assertEquals(0.00363, approach.distanceAu, 1e-9)
        assertEquals(2.32, approach.velocityKmS, 1e-9)
        assertNotNull(approach.diameterMeters)
        assertTrue(approach.diameterMeters!! in 1.0..10.0)
        assertTrue(parseCadJson("{\"fields\":[],\"data\":[]}").isEmpty())
    }
}
