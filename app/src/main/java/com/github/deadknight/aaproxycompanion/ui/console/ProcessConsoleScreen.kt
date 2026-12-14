package com.github.deadknight.aaproxycompanion.ui.console

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.RootScreenValues
import com.github.deadknight.aaproxycompanion.service.WService
import kotlinx.coroutines.*
import okhttp3.ResponseBody
import org.json.JSONObject
import retrofit2.Response
import java.io.IOException

private data class ConsoleLine(val seq:Long,val raw:String)
private fun readText(response:Response<ResponseBody>):String {
    if(!response.isSuccessful){response.errorBody()?.close();throw IOException("HTTP ${response.code()}")}
    return response.body()?.use{it.string()} ?: throw IOException("Empty response")
}

@Composable
internal fun ProcessConsoleScreen(modifier:Modifier,navController:NavController,legacy:ConsoleViewModel){
    var archive by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize()){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(!archive) Button(onClick={}){Text("Live console")} else OutlinedButton(onClick={RootScreenValues.rootActions.value=null;archive=false}){Text("Live console")}
            if(archive) Button(onClick={}){Text("Archive")} else OutlinedButton(onClick={archive=true}){Text("Archive")}
        }
        Box(Modifier.weight(1f)){
            if(archive){
                DisposableEffect(Unit){onDispose{RootScreenValues.rootActions.value=null}}
                ConsoleScreen(navController,legacy,ConsoleTabDestination.AA_PROXY)
            }else LiveConsolePanel()
        }
    }
}

@Composable
private fun LiveConsolePanel(){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val scope=rememberCoroutineScope()
    var live by remember { mutableStateOf(false) }
    var generation by remember { mutableStateOf(0) }
    var follow by remember { mutableStateOf(true) }
    var filter by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Paused") }
    var rows by remember { mutableStateOf(emptyList<ConsoleLine>()) }
    var runId by remember { mutableStateOf<String?>(null) }
    var after by remember { mutableStateOf<Long?>(null) }
    var saveSnapshot by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val list=rememberLazyListState()
    val shown=remember(rows,filter){val q=filter.split(',').map{it.trim()}.filter{it.isNotEmpty()};rows.filter{line->q.isEmpty() || q.any{ConsoleAnsi.plain(line.raw).contains(it,ignoreCase=true)}}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null){val data=saveSnapshot;saving=true;scope.launch{try{withContext(Dispatchers.IO){val output=context.contentResolver.openOutputStream(uri,"wt")?:throw IOException("Cannot open document");output.use{it.write(data.toByteArray(Charsets.UTF_8))}};notice="Saved local console history."}catch(e:CancellationException){throw e}catch(e:Exception){notice="Save failed: ${e.message}"}finally{saving=false;saveSnapshot=""}}}else saveSnapshot=""
    }
    LaunchedEffect(live,generation,lifecycle){
        if(!live)return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            while(isActive){
                try{
                    status="Connecting / polling…"
                    if(!WService.instance().hasConnection())throw IOException("Proxy not connected")
                    val p=withContext(Dispatchers.IO){JSONObject(readText(WService.instance().webApi.getLiveLogs(after,runId,16)))}
                    currentCoroutineContext().ensureActive()
                    val id=p.getString("run_id");val next=p.getLong("next_after");val old=if(p.optBoolean("reset") || runId!=null && runId!=id) emptyList() else rows
                    val entries=p.getJSONArray("entries");val added=ArrayList<ConsoleLine>()
                    for(i in 0 until entries.length()){val e=entries.getJSONObject(i);added.add(ConsoleLine(e.getLong("seq"),e.getString("text")))}
                    val last=old.lastOrNull()?.seq ?: -1L
                    rows=(old+added.filter{it.seq>last}).takeLast(1000)
                    runId=id;after=next
                    status="Live · ${if(p.optBoolean("ram_only")) "RAM only" else "RAM history"} · dropped ${p.optLong("dropped")}${if(p.optBoolean("gap")) " · history gap" else ""}"
                    delay(1500)
                }catch(e:CancellationException){throw e}catch(e:Exception){currentCoroutineContext().ensureActive();status="Unavailable: ${e.message ?: "request failed"}";delay(4000)}
            }
        }
    }
    LaunchedEffect(shown.lastOrNull()?.seq,shown.size,follow,runId){if(follow && shown.isNotEmpty())list.scrollToItem(shown.lastIndex)}
    Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            if(live) Button(onClick={generation++}){Text("Reconnect")}else OutlinedButton(onClick={live=true;generation++}){Text("Start / reconnect")}
            if(!live) Button(onClick={}){Text("Pause")}else OutlinedButton(onClick={live=false;status="Paused"}){Text("Pause")}
        }
        OutlinedTextField(filter,{filter=it},label={Text("Filter visible lines")},placeholder={Text("e.g. wasm, WARN, error")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Switch(checked=follow,onCheckedChange={follow=it});Text("Follow tail");TextButton(enabled=rows.isNotEmpty() && !saving,onClick={saveSnapshot=rows.joinToString("\n"){it.raw}+"\n";picker.launch("aa-proxy-console-${System.currentTimeMillis()}.txt")}){Text("Save text")}}
        Text(if(live)status else "Paused",style=MaterialTheme.typography.bodySmall)
        if(notice.isNotEmpty())Text(notice,style=MaterialTheme.typography.bodySmall)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Color(0xff151b25)).padding(4.dp),state=list){items(shown,key={it.seq}){line->
            val parts=remember(line.raw){ConsoleAnsi.parse(line.raw)}
            val plain=remember(parts){parts.joinToString(""){it.text}}
            val level=when{plain.contains("[ERROR]")->Color(0xffef7575);plain.contains("[WARN]")->Color(0xffe7c76c);plain.contains("[INFO]")->Color(0xff70d998);plain.contains("[DEBUG]")->Color(0xff9cc5ff);else->Color(0xffd8dee9)}
            val annotated=remember(parts,level){buildAnnotatedString{for(p in parts){withStyle(SpanStyle(color=p.foreground?.let{Color(it or 0xff000000.toInt())}?:level,background=p.background?.let{Color(it or 0xff000000.toInt())}?:Color.Unspecified,fontWeight=if(p.bold)FontWeight.Bold else null,fontStyle=if(p.italic)FontStyle.Italic else null,textDecoration=if(p.underline)TextDecoration.Underline else null)){append(p.text)}}}}
            Text(annotated,color=Color(0xffd8dee9),fontFamily=FontFamily.Monospace,fontSize=11.sp)
        }}
    }
}

@Composable
internal fun RuntimeDiagnosticsPanel(){
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var runtime by remember { mutableStateOf("") }
    var audio by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf("") }
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text("Runtime diagnostics",style=MaterialTheme.typography.titleMedium)
        OutlinedButton(enabled=!busy,onClick={scope.launch{
            busy=true;problem="";runtime="";audio=""
            try{
                try{runtime=withContext(Dispatchers.IO){val a=org.json.JSONArray(readText(WService.instance().webApi.getWasmRuntime()));(0 until a.length()).joinToString("\n\n"){i->val x=a.getJSONObject(i);val r=x.getJSONObject("runtime");x.getString("name")+"\n"+listOf("quarantined","calls","errors","busy_bypass","filtered","p95_us_upper","p99_us_upper","max_us").joinToString(" · "){k->"$k=${r.optString(k,"—")}"}}.ifEmpty{"No hooks"}}}catch(e:CancellationException){throw e}catch(e:Exception){problem="WASM: ${e.message}"}
                try{audio=withContext(Dispatchers.IO){val a=JSONObject(readText(WService.instance().webApi.getAudioSourceStatus()));listOf("state","ready","reason","focus","auto","auto_failed","speed_fresh","sent","acked","ack_session_mismatch","ack_invalid","changed_packets","peak_s16").joinToString("\n"){k->"$k: ${a.optString(k,"—")}"}}}catch(e:CancellationException){throw e}catch(e:Exception){problem=(problem+"\nAudio: ${e.message}").trim()}
            }finally{busy=false}
        }}){Text(if(busy)"Reading…" else "Refresh diagnostics")}
        if(runtime.isNotEmpty())Text(runtime,style=MaterialTheme.typography.bodySmall)
        if(audio.isNotEmpty())Text(audio,style=MaterialTheme.typography.bodySmall)
        if(problem.isNotEmpty())Text(problem,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
    }
}
