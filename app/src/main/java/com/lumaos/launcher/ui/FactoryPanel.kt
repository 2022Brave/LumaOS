package com.lumaos.launcher.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.data.*
import kotlinx.coroutines.CancellationException

@Composable fun FactoryPanel(catalog:LauncherCatalog,canEdit:Boolean){
    val context=LocalContext.current
    val bindings=remember{FactoryApps(context)}
    var apps by remember{mutableStateOf<List<Launchable>>(emptyList())}
    var selected by remember{mutableStateOf<FactoryRole?>(null)}
    var revision by remember{mutableIntStateOf(0)}
    var message by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(selected){if(selected!=null)try{apps=catalog.apps()}catch(e:CancellationException){throw e}catch(_:Exception){message="Unable to list installed apps."}}
    LaunchedEffect(canEdit){if(!canEdit)selected=null}
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("Factory automotive apps",style=MaterialTheme.typography.titleLarge)
        FactoryRole.entries.forEach{role->
            val id=remember(role,revision){bindings.get(role)}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                FilledTonalButton(onClick={if(id==null||!catalog.launch(id))message="Choose an installed factory app first."},enabled=id!=null&&(role!=FactoryRole.CAMERA||canEdit),modifier=Modifier.weight(1f)){Text(role.label)}
                TextButton(onClick={selected=role},enabled=canEdit){Text("Assign")}
            }
        }
        Text("Explicitly launch installed OEM activities. No automatic camera switching, reverse-gear interception, Android Auto receiver emulation or CANbus writes.",style=MaterialTheme.typography.bodySmall)
        message?.let{Text(it,color=MaterialTheme.colorScheme.error)}
    }
    selected?.let{role->
        var query by remember(role){mutableStateOf("")}
        AlertDialog(onDismissRequest={selected=null},title={Text("Assign "+role.label)},text={
            Column(Modifier.heightIn(max=360.dp)){
                OutlinedTextField(query,{query=it},label={Text("Find factory app")},singleLine=true)
                LazyColumn(Modifier.weight(1f,false)){
                    items(apps.filter{it.label.contains(query,true)||it.packageName.contains(query,true)},key={it.component}){app->
                        TextButton(onClick={if(canEdit){bindings.set(role,app.component);revision++;selected=null}}){Text(app.label+" · "+app.packageName)}
                    }
                }
            }
        },confirmButton={TextButton(onClick={if(canEdit){bindings.set(role,null);revision++;selected=null}}){Text("Clear assignment")}},dismissButton={TextButton(onClick={selected=null}){Text("Cancel")}})
    }
}
