package com.lumaos.launcher.data
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class LegacyPlacesTest{
    @Test fun preservesHomeAndFavorites(){
        val home="""{"n":"Old home","s":"Address","la":30.0,"lo":78.0}"""
        val fav="""[{"n":"Duplicate","la":30.0,"lo":78.0},{"n":"Cafe","s":"Road","la":30.01,"lo":78.01}]"""
        val r=LegacyPlaces.parse(home,null,fav)
        assertEquals(0,r.invalid);assertEquals(2,r.records.size)
        assertEquals("Home",r.records[0].name);assertEquals(78.0,r.records[0].lon,0.0)
        assertTrue(r.records.all{it.pinned})
        assertEquals(r.records.map{it.id},LegacyPlaces.parse(home,null,fav).records.map{it.id})
    }
    @Test fun flagsMalformedWithoutDiscardingValid(){
        val r=LegacyPlaces.parse("{bad",null,"""[{"n":"Valid","la":30.0,"lo":78.0},{"n":"Invalid","la":999,"lo":78.0}]""")
        assertEquals(2,r.invalid);assertEquals(1,r.records.size)
    }
}
