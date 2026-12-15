package com.lumaos.launcher.data
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class PlaceBackupTest{
    @Test fun roundTrip(){val p=SavedPlace(name="Home",address="Test",lat=30.0,lon=78.0,category="Personal",pinned=true);assertEquals(listOf(p),PlaceBackup.decode(PlaceBackup.encode(listOf(p))))}
    @Test(expected=IllegalArgumentException::class) fun rejectWrongVersion(){PlaceBackup.decode("""{"format":"LumaOS Saved Places","version":2,"places":[]}""")}
}
