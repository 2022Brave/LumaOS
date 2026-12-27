package com.lumaos.launcher.ui
import androidx.compose.foundation.*
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.data.*
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalFoundationApi::class,ExperimentalLayoutApi::class)
@Composable fun AppDrawer(catalog:LauncherCatalog,canEdit:Boolean,modifier:Modifier=Modifier){
    var apps by remember(catalog){mutableStateOf(catalog.cachedApps().orEmpty())}
    var packs by remember{mutableStateOf<List<IconPack>>(emptyList())}
    var selectedPack by remember{mutableStateOf(catalog.pack())}
    var pinned by remember{mutableStateOf(catalog.pinned())}
    var hidden by remember{mutableStateOf(catalog.hidden())}
    var recent by remember{mutableStateOf(catalog.recent())}
    var musicApp by remember{mutableStateOf(catalog.preferredMusic())}
    var query by remember{mutableStateOf("")}
    var showHidden by remember{mutableStateOf(false)}
    var showPacks by remember{mutableStateOf(false)}
    var edit by remember{mutableStateOf<Launchable?>(null)}
    var customizing by remember{mutableStateOf(false)}
    var refresh by remember{mutableIntStateOf(0)}
    var loading by remember{mutableStateOf(true)}
    var error by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(canEdit){if(!canEdit){edit=null;showPacks=false;showHidden=false;customizing=false}}
    LaunchedEffect(refresh,selectedPack){
        loading=true;error=null
        try{apps=catalog.apps();packs=catalog.packs();recent=catalog.recent();musicApp=catalog.preferredMusic()}catch(e:CancellationException){throw e}catch(e:Exception){error="Unable to list installed apps."}finally{loading=false}
    }
    val modern=LocalLumaV4.current
    val style=LocalShellStyle.current
    val c=MaterialTheme.colorScheme
    val retro=style==ShellStyle.RETRO
    Column(modifier.fillMaxSize().padding(horizontal=if(modern)8.dp else 6.dp).testTag("apps-layout-${style.name}"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(if(LocalLumaV4.current)"All apps" else "Apps",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f))
            TextButton(onClick={refresh++}){Text("Refresh")}
            TextButton(onClick={customizing=true},enabled=canEdit&&!customizing){Text("Customize")}
            if(customizing)TextButton(onClick={customizing=false;showHidden=false}){Text("Done")}
        }
        if(customizing&&canEdit)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(showHidden,{showHidden=!showHidden},{Text("Hidden apps")})
            OutlinedButton(onClick={showPacks=true}){Text("Icon pack")}
        }
        OutlinedTextField(
            query,{query=it},Modifier.fillMaxWidth(),label={Text("Find installed app")},singleLine=true,
            trailingIcon=if(query.isNotEmpty()){{IconButton(onClick={query=""},modifier=Modifier.size(48.dp)){Text("×",style=MaterialTheme.typography.titleLarge)}}}else null
        )
        if(loading){
            LinearProgressIndicator(Modifier.fillMaxWidth())
            if(apps.isEmpty())Text("Loading installed apps…",style=MaterialTheme.typography.bodyMedium)
        }
        error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        val recentLaunchables=if(query.isBlank()&&!showHidden){
            recent.mapNotNull{id->apps.firstOrNull{it.component==id&&it.component !in hidden}}
        }else emptyList()
        if(recentLaunchables.isNotEmpty()){
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("Recent",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    recentLaunchables.forEach{a->
                        FilledTonalButton(
                            onClick={if(catalog.launch(a.component))recent=catalog.recent() else error="App unavailable. Refresh the list."},
                            contentPadding=PaddingValues(horizontal=10.dp,vertical=6.dp)
                        ){
                            a.icon?.let{Image(it.asImageBitmap(),null,Modifier.size(22.dp));Spacer(Modifier.width(6.dp))}
                            Text(a.label,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        val visible=apps.filter{(if(showHidden)it.component in hidden else it.component !in hidden)&&it.label.contains(query,true)}
        LazyVerticalGrid(columns=GridCells.Adaptive(if(modern&&retro)220.dp else if(modern&&style==ShellStyle.GLASS)100.dp else 132.dp),modifier=Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            val ordered=visible.sortedWith(compareByDescending<Launchable>{it.component in pinned}.thenBy{it.label.lowercase()})
            items(ordered,key={it.component}){a->
                val isMusic=a.component==musicApp
                val isPinned=a.component in pinned
                val shape=if(modern&&style==ShellStyle.GLASS)RoundedCornerShape(24.dp)else instrumentShape(if(isPinned)0 else 1,retro)
                Surface(shape=shape,color=if(modern&&retro)c.surfaceContainerLow else if(modern&&style==ShellStyle.GLASS)Color.Transparent else if(isPinned)c.primaryContainer else c.surface,
                    border=if(!LocalLumaV4.current&&(isPinned||retro))BorderStroke(1.dp,MaterialTheme.colorScheme.primary.copy(alpha=if(isPinned).8f else .38f)) else null,
                    modifier=Modifier.height(if(modern&&retro)72.dp else 112.dp).clip(shape).then(if(modern&&style==ShellStyle.GLASS)Modifier.background(Brush.verticalGradient(listOf(c.primaryContainer.copy(alpha=.66f),c.surface.copy(alpha=.45f))))else Modifier).combinedClickable(
                        onClick={if(!showHidden){if(catalog.launch(a.component))recent=catalog.recent() else error="App unavailable. Refresh the list."}},
                        onLongClick=if(customizing&&canEdit){{edit=a}}else null)){
                    val prefix=(if(isPinned)"★ " else "")+(if(isMusic)"♪ " else "")
                    val image:@Composable (Modifier)->Unit={m->if(a.icon!=null)Image(a.icon.asImageBitmap(),null,m)else Box(m,contentAlignment=Alignment.Center){Text(a.label.take(1),style=MaterialTheme.typography.titleLarge)}}
                    if(modern&&retro)Row(Modifier.fillMaxSize().padding(8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        image(Modifier.size(40.dp))
                        Text(prefix+a.label,Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleMedium)
                    }else Column(Modifier.padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        if(modern&&style==ShellStyle.GLASS)Box(Modifier.size(64.dp).background(c.primaryContainer.copy(alpha=.35f),CircleShape),contentAlignment=Alignment.Center){image(Modifier.size(48.dp))}
                        else image(Modifier.size(48.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(prefix+a.label,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if(!loading&&visible.isEmpty()&&error==null)Text(if(query.isNotBlank())"No matching apps." else if(showHidden)"No hidden apps." else "No launchable apps found. Try Refresh.")
    }
    edit?.takeIf{customizing&&canEdit}?.let{a->
        AlertDialog(onDismissRequest={edit=null},title={Text(a.label)},text={Column{
            TextButton(onClick={catalog.pin(a.component);pinned=catalog.pinned();edit=null}){Text(if(a.component in pinned)"Unpin shortcut" else "Pin shortcut")}
            TextButton(onClick={val next=if(musicApp==a.component)null else a.component;catalog.setPreferredMusic(next);musicApp=next;edit=null}){Text(if(musicApp==a.component)"Clear music player shortcut" else "Set as preferred music player")}
            TextButton(onClick={catalog.hide(a.component);hidden=catalog.hidden();edit=null}){Text(if(a.component in hidden)"Show app" else "Hide app")}
        }},confirmButton={TextButton(onClick={edit=null}){Text("Close")}})
    }
    if(showPacks&&customizing&&canEdit)AlertDialog(onDismissRequest={showPacks=false},title={Text("Installed icon packs")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            TextButton(onClick={catalog.setPack("");selectedPack="";showPacks=false}){Text("System icons")}
            packs.forEach{pack->TextButton(onClick={catalog.setPack(pack.packageName);selectedPack=pack.packageName;showPacks=false}){Text(pack.label)}}
            Text("Common appfilter packs are supported; missing icons use system artwork.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick={showPacks=false}){Text("Close")}})
}
@Composable fun PinnedApps(catalog:LauncherCatalog,modifier:Modifier=Modifier){
    var pinned by remember{mutableStateOf<List<Launchable>>(emptyList())}
    LaunchedEffect(Unit){try{pinned=catalog.apps().filter{it.component in catalog.pinned()&&it.component !in catalog.hidden()}.take(8)}catch(e:CancellationException){throw e}catch(_:Exception){}}
    if(pinned.isNotEmpty())Row(modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        pinned.forEach{app->OutlinedButton(onClick={catalog.launch(app.component)},contentPadding=PaddingValues(horizontal=10.dp,vertical=4.dp)){
            app.icon?.let{Image(it.asImageBitmap(),null,Modifier.size(24.dp));Spacer(Modifier.width(5.dp))}
            Text(app.label,maxLines=1,overflow=TextOverflow.Ellipsis)
        }}
    }
}
