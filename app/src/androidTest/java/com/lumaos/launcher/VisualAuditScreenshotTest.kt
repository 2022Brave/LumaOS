package com.lumaos.launcher

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.test.*
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Captures real rendered UI screenshots across all three themes for the mandatory
 * Design Authenticity & Anti-AI Quality Gate. Artifacts are pulled by CI from
 * files/visual-audit on API 28 (1280x800 landscape) and API 35 (phone portrait).
 */
@RunWith(AndroidJUnit4::class)
class VisualAuditScreenshotTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("luma_ui", 0)
    private var snapshotPrefs: Map<String, *>? = null

    @Before fun savePrefs() {
        snapshotPrefs = HashMap(prefs.all)
    }

    @After fun restorePrefs() {
        PhoneLink.dismissDestination()
        val prev = snapshotPrefs ?: return
        val editor = prefs.edit().clear()
        for ((k, v) in prev) {
            when (v) {
                is Boolean -> editor.putBoolean(k, v)
                is Int -> editor.putInt(k, v)
                is Long -> editor.putLong(k, v)
                is Float -> editor.putFloat(k, v)
                is String -> editor.putString(k, v)
                is Set<*> -> @Suppress("UNCHECKED_CAST") editor.putStringSet(k, v as Set<String>)
            }
        }
        editor.commit()
    }

    private fun applyStyle(style: String, mode: String = "DARK") {
        val editor=prefs.edit()
        for(profile in listOf("spaces_portrait_v1","spaces_landscape_v1")){
            editor.remove(profile+"_grids_v2")
            for(slot in 1..3)editor.remove(profile+"_profile_"+slot+"_v1")
        }
        editor
            .putBoolean("startup_animation", false)
            .putBoolean("immersive_restored_208", true)
            .putBoolean("auto_immersive", false)
            .putBoolean("legacy_shell", false)
            .putBoolean("v4_design_selected", true)
            .remove("spaces_portrait_v1_order").remove("spaces_portrait_v1_selected")
            .remove("spaces_landscape_v1_order").remove("spaces_landscape_v1_selected")
            .remove("spaces_portrait_v1_layouts").remove("spaces_landscape_v1_layouts")
            .putString("shell_style", style)
            .putString("theme_mode", mode)
            .putInt("palette", 0)
            .commit()
    }

    private fun orient(scenario: ActivityScenario<MainActivity>) {
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.P) {
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            compose.waitUntil(timeoutMillis=10000) {
                var landscape=false
                scenario.onActivity{landscape=it.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE}
                landscape
            }
            compose.waitForIdle()
        }
    }

    private fun snap(name: String) {
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        android.os.SystemClock.sleep(300)
        val bmp = runCatching {
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        }.getOrNull() ?: error("Visual audit screenshot unavailable: $name")
        val dir = File(context.filesDir, "visual-audit").apply { mkdirs() }
        try {
            FileOutputStream(File(dir, "$name.png")).use { out ->
                check(bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) { "Could not encode $name" }
            }
            if (Build.VERSION.SDK_INT == 28) {
                org.junit.Assert.assertEquals("Native landscape screenshot width", 1280, bmp.width)
                org.junit.Assert.assertEquals("Native landscape screenshot height", 800, bmp.height)
            }
        } finally {
            bmp.recycle()
        }
    }

    private fun openHomeTile(tag: String) {
        compose.onNodeWithTag("home-grid").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
    }

    private fun assertMapFallback(expectSpeed:Boolean=true) {
        if(BuildConfig.MAPS_CONFIGURED)return
        compose.onNodeWithTag("google-map-unavailable").assertIsDisplayed()
        val retry=compose.onNodeWithTag("google-map-retry").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        if(!expectSpeed)return
        val gauge=compose.onNodeWithTag("drive-speed").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        check(retry.right<=gauge.left||gauge.right<=retry.left||retry.bottom<=gauge.top||gauge.bottom<=retry.top){"Map retry must not overlap speed"}
    }

    private fun assertCustomSpaceLayout(space:String,style:String,reverse:Boolean=false){
        val panel=hasAnyAncestor(hasTestTag("space-panel-$space"))
        val primary=compose.onNode(hasTestTag("space-primary-pane") and panel).assertIsDisplayed()
        val companion=compose.onNode(hasTestTag("space-companion-pane") and panel)
        if(Build.VERSION.SDK_INT==28){
            // 1280x800 at the runner's 288 dpi is about 711x444 dp.
            // Verify an actual horizontal companion, not just a screenshot of the fallback.
            compose.onNode(hasTestTag("space-split-HORIZONTAL") and panel).assertIsDisplayed()
            val left=primary.fetchSemanticsNode().boundsInRoot
            val right=companion.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            compose.onNode(hasTestTag("space-companion-material-$style") and panel).assertIsDisplayed()
            compose.onNodeWithTag("space-position-rail").assertIsDisplayed()
            check((if(reverse)right.right<=left.left else left.right<=right.left)&&left.width>0&&right.width>0){"Space panes must be separate and in requested order"}
        }else{
            // The API 30/35 fixtures are 320x640 dp: deliberately too narrow for a split.
            compose.onNode(hasTestTag("space-split-FULL") and panel).assertIsDisplayed()
            companion.assertDoesNotExist()
        }
    }

    private fun openSpaceEditor(){
        compose.onNodeWithTag("space-edit").assertIsEnabled().performClick()
        if(compose.onAllNodesWithText("I am parked").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithText("I am parked").performClick()
        compose.onNodeWithTag("space-editor").assertIsDisplayed()
        compose.onNodeWithTag("space-layout-preview").assertIsDisplayed()
    }

    // Dialog Compose roots can have a separate window origin on API 28. Drive the
    // actual Android touchscreen stream in screen coordinates from accessibility;
    // never infer an origin or use fixed pixels/density. Verify the live draft at
    // down, move and release rather than relying on animated row placement alone.
    private fun screenBoundsForHandle(label:String):Rect {
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        fun find(node:AccessibilityNodeInfo):Rect? {
            if(node.contentDescription?.toString()=="Drag $label to reorder"){
                val bounds=Rect()
                node.getBoundsInScreen(bounds)
                if(!bounds.isEmpty)return bounds
            }
            for(i in 0 until node.childCount){
                val child=node.getChild(i)?:continue
                try{find(child)?.let{return it}}finally{child.recycle()}
            }
            return null
        }
        val deadline=SystemClock.uptimeMillis()+3000
        do {
            val root=automation.rootInActiveWindow
            if(root!=null){
                try{find(root)?.let{return it}}finally{root.recycle()}
            }
            SystemClock.sleep(50)
        }while(SystemClock.uptimeMillis()<deadline)
        error("Visible Android screen bounds unavailable for $label drag handle")
    }

    private fun assertDragState(space:String,expected:String){
        compose.onNodeWithTag("space-order-drag-$space").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,expected))
    }

    private fun dragCockpitBeforeNavigation(style:String,attempt:String="first"){
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        val from=screenBoundsForHandle("Cockpit")
        val to=screenBoundsForHandle("Navigation")
        check(from.centerY()>to.centerY()){"Expected Cockpit below Navigation: $from / $to"}
        assertDragState("COCKPIT","Position 2 of 6")
        assertDragState("NAVIGATION","Position 1 of 6")
        val downTime=SystemClock.uptimeMillis()
        var x=from.exactCenterX()
        var y=from.exactCenterY()
        fun send(action:Int){
            val event=MotionEvent.obtain(downTime,SystemClock.uptimeMillis(),action,x,y,0)
            try{
                event.source=InputDevice.SOURCE_TOUCHSCREEN
                check(automation.injectInputEvent(event,true)){"Touch injection failed: action=$action at $x,$y"}
            }finally{event.recycle()}
        }
        var released=false
        try{
            send(MotionEvent.ACTION_DOWN)
            compose.waitForIdle()
            assertDragState("COCKPIT","Dragging; Position 2 of 6")
            for(step in 1..16){
                SystemClock.sleep(24)
                val fraction=step/16f
                x=from.exactCenterX()+(to.exactCenterX()-from.exactCenterX())*fraction
                y=from.exactCenterY()+(to.exactCenterY()-from.exactCenterY())*fraction
                send(MotionEvent.ACTION_MOVE)
            }
            compose.waitForIdle()
            assertDragState("COCKPIT","Dragging; Position 2 of 6")
            assertDragState("NAVIGATION","Drop target; Position 1 of 6")
            check(prefs.getString("spaces_landscape_v1_order",null)==null){"Moving must not commit preferences"}
            snap("spaces_editor_drag_$style")
            send(MotionEvent.ACTION_UP)
            released=true
            compose.waitForIdle()
        }catch(failure:Throwable){
            runCatching{snap("spaces_editor_drag_failure_$style")}
            throw failure
        }finally{
            if(!released)runCatching{send(MotionEvent.ACTION_CANCEL)}
        }
        // Keep the released frame even if the lazy row disappears or the dialog closes.
        snap("spaces_editor_drop_${style}_$attempt")
        try {
            compose.onNodeWithTag("space-editor").assertIsDisplayed()
            assertDragState("COCKPIT","Position 1 of 6")
            assertDragState("NAVIGATION","Position 2 of 6")
        } catch (failure: AssertionError) {
            val editorCount=compose.onAllNodesWithTag("space-editor").fetchSemanticsNodes().size
            val listCount=compose.onAllNodesWithTag("space-order-list").fetchSemanticsNodes().size
            val rowCount=compose.onAllNodesWithTag("space-order-row-COCKPIT",useUnmergedTree=true).fetchSemanticsNodes().size
            throw AssertionError("After drop: editor=$editorCount list=$listCount cockpitRow=$rowCount; ${failure.message}",failure)
        }
        // Preserve the rendered-order assertion and require both rows to remain
        // visible without scrolling. The first visible key must not hide Cockpit.
        compose.waitUntil(timeoutMillis=3000){
            val first=compose.onNodeWithTag("space-order-row-COCKPIT").fetchSemanticsNode().boundsInRoot
            val second=compose.onNodeWithTag("space-order-row-NAVIGATION").fetchSemanticsNode().boundsInRoot
            first.top<second.top
        }
        compose.onNodeWithTag("space-order-drag-COCKPIT").assertIsDisplayed()
        compose.onNodeWithTag("space-order-drag-NAVIGATION").assertIsDisplayed()
        val afterCockpit=screenBoundsForHandle("Cockpit")
        val afterNavigation=screenBoundsForHandle("Navigation")
        check(afterCockpit.bottom<=afterNavigation.top){"Dropped rows must be visibly stacked: $afterCockpit / $afterNavigation"}
        check(prefs.getString("spaces_landscape_v1_order",null)==null){"Drag must not commit preferences"}
    }

    @Test fun captureSpaceProfiles(){
        applyStyle("EXPRESSIVE")
        val key=if(Build.VERSION.SDK_INT==28)"spaces_landscape_v1" else "spaces_portrait_v1"
        val slot=key+"_profile_1_v1"
        // Standalone custom canvas data must be included in a named cockpit.
        val grid="COCKPIT~SPEED:0:0:2:4;MEDIA:2:0:2:4"
        prefs.edit().putString(key+"_grids_v2",grid).commit()
        fun showProfiles(){
            openSpaceEditor()
            compose.onNodeWithTag("space-editor-profiles").performClick()
        }
        fun choose(tag:String){
            compose.onNodeWithTag("space-profile-inspector").performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).assertIsDisplayed().performClick()
        }
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            orient(scenario)
            compose.onNodeWithTag("home-Spaces").performClick()
            showProfiles()
            choose("space-profile-store-1")
            choose("space-preset-INSTRUMENTS")
            snap("spaces_profiles_draft")
            compose.onNodeWithTag("space-cancel").performClick()
            compose.onNodeWithTag("space-title-NAVIGATION").assertIsDisplayed()
            check(prefs.getString(slot,null)==null)
            check(prefs.getString(key+"_grids_v2",null)==grid)
            showProfiles()
            choose("space-profile-store-1")
            choose("space-preset-INSTRUMENTS")
            compose.onNodeWithTag("space-save").performClick()
            compose.onNodeWithTag("space-title-COCKPIT").assertIsDisplayed()
            check(prefs.getString(key+"_order",null)?.startsWith("COCKPIT,")==true)
            check(prefs.getString(key+"_grids_v2",null)=="")
            check(prefs.getString(slot,null)?.contains(grid)==true)
        }
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            orient(scenario)
            compose.onNodeWithTag("home-Spaces").performClick()
            compose.onNodeWithTag("space-title-COCKPIT").assertIsDisplayed()
            showProfiles()
            choose("space-profile-load-1")
            compose.onNodeWithTag("space-save").performClick()
            compose.onNodeWithTag("space-title-NAVIGATION").assertIsDisplayed()
            check(prefs.getString(key+"_grids_v2",null)==grid)
        }
    }

    @Test fun captureCustomSpaces(){
        for(style in listOf("EXPRESSIVE","RETRO","GLASS")){
            applyStyle(style)
            val sample="NAVIGATION:MEDIA:EVEN;ROAD:SPEED:PRIMARY"
            prefs.edit().putString("spaces_portrait_v1_layouts",sample).putString("spaces_landscape_v1_layouts",sample).commit()
            ActivityScenario.launch(MainActivity::class.java).use{scenario->
                orient(scenario)
                // Spaces is a header action, not a child of the lazy Home grid.
                compose.onNodeWithTag("home-screen").assertIsDisplayed()
                compose.onNodeWithTag("home-Spaces").assertIsDisplayed().performClick()
                compose.onNodeWithTag("space-title-NAVIGATION").assertIsDisplayed()
                assertCustomSpaceLayout("NAVIGATION",style)
                compose.onNodeWithTag("drive-status-bar").assertIsDisplayed()
                assertMapFallback()
                snap("spaces_navigation_custom_$style")
                openSpaceEditor()
                snap("spaces_editor_order_$style")
                if(Build.VERSION.SDK_INT==28){
                    // Both handles are visible on this fixture; no programmatic scroll
                    // or synthetic local-root swipe while the Android dialog is moving.
                    compose.onNodeWithTag("space-order-drag-COCKPIT").assertIsDisplayed()
                    compose.onNodeWithTag("space-order-drag-NAVIGATION").assertIsDisplayed()
                    dragCockpitBeforeNavigation(style)
                }
                compose.onNodeWithTag("space-cancel").performClick()
                compose.onNodeWithTag("space-editor").assertDoesNotExist()
                openSpaceEditor()
                if(Build.VERSION.SDK_INT==28){
                    // Cancel must restore the original order, while a second drag and
                    // explicit Save must survive closing and reopening the workspace.
                    assertDragState("NAVIGATION","Position 1 of 6")
                    assertDragState("COCKPIT","Position 2 of 6")
                    // Allow the newly opened native dialog to render before injecting
                    // window-coordinate input, exactly as for the first drag.
                    snap("spaces_editor_reopened_$style")
                    dragCockpitBeforeNavigation(style,"second")
                    compose.onNodeWithTag("space-save").performClick()
                    compose.onNodeWithTag("space-editor").assertDoesNotExist()
                    val saved=prefs.getString("spaces_landscape_v1_order",null)
                    check(saved?.split(",")?.take(2)==listOf("COCKPIT","NAVIGATION")){
                        "Explicit Save must persist the dragged order: $saved"
                    }
                    openSpaceEditor()
                    assertDragState("COCKPIT","Position 1 of 6")
                    assertDragState("NAVIGATION","Position 2 of 6")
                    // Restore defaults so the remaining navigation/layout audit is independent.
                    compose.onNodeWithText("Reset").performClick()
                    compose.onNodeWithTag("space-save").performClick()
                    compose.onNodeWithTag("space-editor").assertDoesNotExist()
                    openSpaceEditor()
                    assertDragState("NAVIGATION","Position 1 of 6")
                    assertDragState("COCKPIT","Position 2 of 6")
                }
                compose.onNodeWithTag("space-editor-layout").performClick()
                compose.onNodeWithTag("space-layout-inspector").performScrollToNode(hasTestTag("space-layout-size"))
                compose.onNodeWithTag("space-layout-size").assertIsDisplayed().performSemanticsAction(SemanticsActions.SetProgress){
                    check(it(70f)){"Resize action not handled"}
                }
                compose.onNodeWithTag("space-layout-inspector").performScrollToNode(hasTestTag("space-layout-companion-first"))
                compose.onNodeWithTag("space-layout-companion-first").assertIsDisplayed().performClick()
                snap("spaces_editor_layout_$style")
                compose.onNodeWithTag("space-save").performClick()
                compose.onNodeWithTag("space-editor").assertDoesNotExist()
                val key=if(Build.VERSION.SDK_INT==28)"spaces_landscape_v1_layouts" else "spaces_portrait_v1_layouts"
                check(prefs.getString(key,null)?.contains("NAVIGATION:MEDIA:EVEN:70:COMPANION_FIRST")==true){"Explicit Save must persist ratio and placement"}
                assertCustomSpaceLayout("NAVIGATION",style,reverse=true)
                assertMapFallback()
                compose.onNodeWithTag("space-next").performClick()
                compose.onNodeWithTag("space-title-COCKPIT").assertIsDisplayed()
                compose.onNodeWithTag("space-next").performClick()
                compose.onNodeWithTag("space-title-ROAD").assertIsDisplayed()
                assertCustomSpaceLayout("ROAD",style)
                if(Build.VERSION.SDK_INT==28){
                    compose.onNodeWithText("Observed crawling").assertIsDisplayed()
                    compose.onNodeWithText("Motion sample coverage").assertIsDisplayed()
                }
                snap("spaces_road_custom_$style")
            }
        }
    }

    @Test fun captureThemesForVisualAudit() {
        for (style in listOf("EXPRESSIVE", "RETRO", "GLASS")) {
            applyStyle(style, "DARK")
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                orient(scenario)
                compose.onNodeWithTag("home-screen").assertIsDisplayed()
                snap("home_$style")

                // Synthetic status only: no Bluetooth hardware is connected.
                val previousLinkState=PhoneLink.state.value
                try{
                    scenario.onActivity{PhoneLink.update(PhoneLinkState(true,false,false,"Ready for the selected paired phone",PhoneLinkPhase.WAITING_FOR_PEER))}
                    openHomeTile("home-Phone")
                    compose.onNodeWithTag("phone-link-phase").assertIsDisplayed()
                    compose.onNodeWithTag("phone-link-disconnect").assertIsDisplayed()
                    snap("phone_waiting_synthetic_$style")
                }finally{scenario.onActivity{PhoneLink.update(previousLinkState)}}
                compose.onNodeWithContentDescription("Home").performClick()

                // All actual Spaces use the same theme provider. Keyless maps remain unavailable,
                // not fabricated. Exercise the dedicated selector, accessible buttons and return.
                compose.onNodeWithTag("home-Spaces").performClick()
                compose.onNodeWithTag("luma-spaces").assertIsDisplayed()
                compose.onNodeWithTag("space-title-NAVIGATION").assertIsDisplayed()
                compose.onNodeWithTag("drive-status-bar").assertIsDisplayed()
                assertMapFallback()
                snap("spaces_navigation_$style")
                compose.onNodeWithTag("space-next").performClick()
                compose.onNodeWithTag("space-title-COCKPIT").assertIsDisplayed()
                compose.onNodeWithTag("space-speed").assertIsDisplayed()
                snap("spaces_cockpit_$style")
                if(Build.VERSION.SDK_INT==28){
                    compose.onNodeWithTag("space-swipe-region").performTouchInput{swipeLeft()}
                }else compose.onNodeWithTag("space-next").performClick()
                compose.onNodeWithTag("space-title-ROAD").assertIsDisplayed().assertTextEquals(if(style=="RETRO")"ROAD INTELLIGENCE" else "Road Intelligence")
                snap("spaces_road_$style")
                compose.onNodeWithTag("space-next").performClick()
                compose.onNodeWithTag("space-title-VEHICLE").assertIsDisplayed()
                snap("spaces_vehicle_$style")
                compose.onNodeWithTag("space-next").performClick()
                compose.onNodeWithTag("space-title-MUSIC").assertIsDisplayed()
                compose.onNodeWithTag("full-music-panel").assertIsDisplayed()
                compose.onNodeWithTag("space-next").performClick()
                compose.onNodeWithTag("space-title-FINANCE").assertIsDisplayed()
                snap("spaces_finance_$style")
                compose.onNodeWithTag("space-open-map").performClick()
                compose.onNodeWithTag("v4-drive").assertIsDisplayed()
                compose.onNodeWithContentDescription("Home").performClick()


                openHomeTile("home-Cockpit")
                compose.onNodeWithTag("v4-drive").assertIsDisplayed()
                compose.onNodeWithTag("drive-status-bar").assertIsDisplayed()
                compose.onNodeWithTag("drive-speed").assertIsDisplayed()
                assertMapFallback()
                snap("drive_$style")

                // A synthetic local receipt while on Drive must not push a dialog
                // or change the page. Deliberate Phone Link review opens Search.
                scenario.onActivity{PhoneLink.receiveDestination("Synthetic shared destination")}
                compose.onNodeWithTag("v4-drive").assertIsDisplayed()
                compose.onNodeWithText("Destination from phone").assertDoesNotExist()
                compose.onNodeWithTag("shared-destination-inbox").assertDoesNotExist()
                compose.onNodeWithContentDescription("Home").performClick()
                openHomeTile("home-Phone")
                compose.onNodeWithTag("shared-destination-inbox").assertIsDisplayed()
                snap("phone_inbox_synthetic_$style")
                compose.onNodeWithTag("shared-destination-review").assertIsEnabled().performClick()
                compose.onNodeWithTag("destination-results").assertIsDisplayed()
                compose.onNodeWithTag("shared-destination-query").assertTextEquals("Synthetic shared destination")
                check(PhoneLink.destination.value==null){"Review should claim the displayed destination"}
                compose.onNodeWithText("Clear").performClick()
                compose.onNodeWithTag("shared-destination-query").assertDoesNotExist()

                compose.onNodeWithContentDescription("Home").performClick()
                openHomeTile("home-Music")
                compose.onNodeWithTag("full-music-panel").assertIsDisplayed()
                snap("music_$style")

                compose.onNodeWithContentDescription("Home").performClick()
                openHomeTile("home-Map")
                if (BuildConfig.MAPS_CONFIGURED) {
                    compose.onNodeWithTag("live-map").assertIsDisplayed()
                } else {
                    assertMapFallback(expectSpeed=false)
                }
                snap("map_$style")

                compose.onNodeWithContentDescription("Home").performClick()
                openHomeTile("home-Vehicle")
                compose.onNodeWithTag("v4-vehicle").assertIsDisplayed()
                snap("vehicle_$style")
                if(Build.VERSION.SDK_INT==28){
                    compose.onNodeWithTag("engine-overview-$style").assertIsDisplayed()
                    for(tag in listOf("vehicle-rpm","vehicle-speed","vehicle-coolant"))compose.onNodeWithTag(tag).assertIsDisplayed()
                }

                compose.onNodeWithText("Vehicle hub · fuel, parking & reminders").performClick()
                compose.onNodeWithTag("vehicle-hub-list").performScrollToNode(hasTestTag("local-trip-history"))
                compose.onNodeWithTag("local-trip-history").assertIsDisplayed()
                snap("trip_log_$style")

                compose.onNodeWithContentDescription("Home").performClick()
                openHomeTile("home-Apps")
                compose.onNodeWithTag("apps-layout-$style").assertIsDisplayed()
                snap("apps_$style")

                compose.onNodeWithContentDescription("Home").performClick()
                compose.onNodeWithTag("home-Settings").performClick()
                compose.onNodeWithTag("page-Settings").assertIsDisplayed()
                snap("settings_$style")

                compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("settings-section-APPEARANCE"))
                compose.onNodeWithTag("settings-section-APPEARANCE").performClick()
                compose.onNodeWithTag("settings-list").assertIsDisplayed()
                snap("appearance_$style")

                compose.onNodeWithText("‹ Back").performClick()
                compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("settings-section-CONNECTIVITY"))
                compose.onNodeWithTag("settings-section-CONNECTIVITY").performClick()
                compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Open control centre"))
                compose.onNodeWithText("Open control centre").performClick()
                compose.onNodeWithTag("control-layout-$style").assertIsDisplayed()
                snap("control_$style")
                if(Build.VERSION.SDK_INT==28){
                    compose.onNodeWithTag("control-volume").assertIsDisplayed()
                    compose.onNodeWithTag("control-brightness").assertIsDisplayed()
                }
            }
        }

        applyStyle("EXPRESSIVE", "LIGHT")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            orient(scenario)
            compose.onNodeWithTag("home-screen").assertIsDisplayed()
            snap("home_EXPRESSIVE_LIGHT")
        }
    }
}
