package com.lumaos.launcher.data
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class PlacesTest {
    @Test fun uniqueCoordinatesAndDurability()=runBlocking {
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        val name="places-regression-test.db"
        c.deleteDatabase(name)
        var db=Room.databaseBuilder(c,LumaDatabase::class.java,name).build()
        try{
            val p=SavedPlace(name="Test",address="",lat=30.0,lon=78.0)
            assertTrue(db.places().insert(p)!=-1L)
            assertEquals(-1L,db.places().insert(p.copy(id="other")))
            db.close()
            db=Room.databaseBuilder(c,LumaDatabase::class.java,name).build()
            assertEquals(p.id,db.places().find(30.0,78.0)?.id)
            db.places().update(p.copy(name="Renamed"))
            assertEquals("Renamed",db.places().find(30.0,78.0)?.name)
            db.places().delete(p)
            assertNull(db.places().find(30.0,78.0))
        }finally{db.close();c.deleteDatabase(name)}
    }
}
