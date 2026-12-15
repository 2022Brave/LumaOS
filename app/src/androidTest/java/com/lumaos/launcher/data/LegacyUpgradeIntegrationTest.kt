package com.lumaos.launcher.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LegacyUpgradeIntegrationTest {
    @Test fun importsRealLegacyPreferenceKeysWithoutDeletingOrDuplicating()=runBlocking {
        val target=InstrumentationRegistry.getInstrumentation().targetContext
        val context=object:ContextWrapper(target){
            override fun getSharedPreferences(name:String,mode:Int):SharedPreferences =
                target.getSharedPreferences("upgrade_fixture_"+name,mode)
        }
        val old=context.getSharedPreferences("launcher",Context.MODE_PRIVATE)
        val marker=context.getSharedPreferences("luma_migrations",Context.MODE_PRIVATE)
        old.edit().clear().commit();marker.edit().clear().commit()
        val home="""{"n":"Old home","s":"Street","la":30.0,"lo":78.0}"""
        val favorites="""[{"n":"Cafe","s":"Road","la":30.01,"lo":78.01}]"""
        old.edit().putString("nav_home",home).putString("nav_favs",favorites).commit()
        val db=Room.inMemoryDatabaseBuilder(target,LumaDatabase::class.java).build()
        try {
            val repository=PlaceRepository(context,db)
            repository.migrateLegacy();repository.migrateLegacy()
            assertEquals(2,db.places().all().size)
            assertEquals("Home",db.places().find(30.0,78.0)?.name)
            assertEquals("Cafe",db.places().find(30.01,78.01)?.name)
            assertEquals(home,old.getString("nav_home",null))
            assertEquals(favorites,old.getString("nav_favs",null))
            assertTrue(marker.getBoolean("places_v1_imported",false))
        } finally {
            db.close();old.edit().clear().commit();marker.edit().clear().commit()
        }
    }
}
