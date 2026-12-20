package com.notes.liquid

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class Note(
    val id: Long = System.currentTimeMillis(),
    val title: String = "",
    val body: String = "",
    val folder: String = "All Notes",
    val tags: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val deleted: Boolean = false,
    val updated: Long = System.currentTimeMillis()
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NotesApp() }
    }
}

private fun loadNotes(ctx: Context): MutableList<Note> {
    val raw = ctx.getSharedPreferences("notes", Context.MODE_PRIVATE).getString("data", "[]") ?: "[]"
    val arr = JSONArray(raw)
    return MutableList(arr.length()) { i ->
        val o = arr.getJSONObject(i)
        Note(o.optLong("id"), o.optString("title"), o.optString("body"),
            o.optString("folder", "All Notes"), o.optString("tags"), o.optBoolean("pinned"),
            o.optBoolean("archived"), o.optBoolean("deleted"), o.optLong("updated"))
    }
}
private fun saveNotes(ctx: Context, notes: List<Note>) {
    val a = JSONArray()
    notes.forEach { n ->
        a.put(JSONObject().put("id", n.id).put("title", n.title).put("body", n.body)
            .put("folder", n.folder).put("tags", n.tags).put("pinned", n.pinned)
            .put("archived", n.archived).put("deleted", n.deleted).put("updated", n.updated))
    }
    ctx.getSharedPreferences("notes", Context.MODE_PRIVATE).edit().putString("data", a.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesApp() {
    val ctx = LocalContext.current
    val notes = remember { mutableStateListOf<Note>().apply { addAll(loadNotes(ctx)) } }
    var selected by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("All Notes") }
    var showSettings by remember { mutableStateOf(false) }
    var theme by remember { mutableStateOf(ctx.getSharedPreferences("prefs", 0).getString("theme", "Liquid") ?: "Liquid") }
    var fontSize by remember { mutableFloatStateOf(ctx.getSharedPreferences("prefs", 0).getFloat("font", 18f)) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf("") }
    var folders by remember { mutableStateOf(listOf("All Notes", "Personal", "Work", "Study", "Ideas")) }
    val current = notes.firstOrNull { it.id == selected }
    val dark = theme != "Light"
    val bg = when(theme) { "AMOLED" -> Color(0xFF000000); "Light" -> Color(0xFFF4F4F7); else -> Color(0xFF101116) }
    val fg = if (dark) Color(0xFFF5F5F7) else Color(0xFF17171B)
    val muted = if (dark) Color(0xFF9B9DA8) else Color(0xFF777984)
    val glass = if (theme == "Liquid") Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x0DFFFFFF), Color(0x22A9B8D8))) else Brush.linearGradient(listOf(if(dark) Color(0xFF202127) else Color.White, if(dark) Color(0xFF191A20) else Color(0xFFECECF2)))
    fun persist() = saveNotes(ctx, notes)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) ctx.contentResolver.openOutputStream(uri)?.use { out ->
            val arr = JSONArray()
            notes.filter { !it.deleted }.forEach { n -> arr.put(JSONObject().put("title", n.title).put("body", n.body).put("folder", n.folder).put("tags", n.tags).put("pinned", n.pinned)) }
            out.write(arr.toString(2).toByteArray())
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runCatching {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
            if (text.trim().startsWith("[")) {
                val arr = JSONArray(text)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    notes.add(Note(title=o.optString("title"), body=o.optString("body"), folder=o.optString("folder","All Notes"), tags=o.optString("tags"), pinned=o.optBoolean("pinned")))
                }
            } else notes.add(Note(title="Imported note", body=text))
            persist()
        }
    }

    MaterialTheme(colorScheme = if(dark) darkColorScheme(background=bg, surface=Color(0xFF202127), onBackground=fg, onSurface=fg, primary=Color(0xFFB9C8FF)) else lightColorScheme(background=bg, surface=Color.White, onBackground=fg, onSurface=fg)) {
        Surface(Modifier.fillMaxSize(), color=bg) {
            AnimatedContent(targetState = selected, label = "screen", transitionSpec = {
                (fadeIn(tween(220)) + slideInHorizontally { it / 18 }) togetherWith
                    (fadeOut(tween(150)) + slideOutHorizontally { -it / 24 })
            }) { id ->
                if (id != null) {
                    val note = notes.firstOrNull { it.id == id }
                    if (note != null) NoteEditor(note, fg, muted, glass, fontSize,
                        onBack={ selected=null; persist() },
                        onChange={ updated -> val ix=notes.indexOfFirst { it.id==id }; if(ix>=0) notes[ix]=updated.copy(updated=System.currentTimeMillis()); persist() },
                        onDelete={ val ix=notes.indexOfFirst { it.id==id }; if(ix>=0) notes[ix]=notes[ix].copy(deleted=true); selected=null; persist() })
                    else selected=null
                } else if (showSettings) {
                    SettingsScreen(theme, fontSize, fg, muted, glass,
                        onTheme={ theme=it; ctx.getSharedPreferences("prefs",0).edit().putString("theme",it).apply() },
                        onFont={ fontSize=it; ctx.getSharedPreferences("prefs",0).edit().putFloat("font",it).apply() },
                        onBack={showSettings=false}, onExport={exportLauncher.launch("notes-backup.json")}, onImport={importLauncher.launch("*/*")})
                } else {
                    Column(Modifier.fillMaxSize().background(bg).padding(horizontal=18.dp)) {
                        Spacer(Modifier.height(18.dp))
                        Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween, modifier=Modifier.fillMaxWidth()) {
                            Column {
                                Text("NOTES.", fontSize=30.sp, fontWeight=FontWeight.Bold, color=fg, letterSpacing=(-1).sp)
                                Text(if(folder=="All Notes") "Your thoughts, collected." else folder, color=muted, fontSize=13.sp)
                            }
                            Row {
                                IconButton(onClick={showSettings=true}) { Icon(Icons.Default.Tune, "Settings", tint=fg) }
                                IconButton(onClick={showFolderDialog=true}) { Icon(Icons.Default.FolderOpen, "Folders", tint=fg) }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(glass).border(1.dp, Color.White.copy(.12f), RoundedCornerShape(18.dp)).padding(horizontal=14.dp, vertical=13.dp), verticalAlignment=Alignment.CenterVertically) {
                            Icon(Icons.Default.Search, null, tint=muted)
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(query, {query=it}, Modifier.weight(1f), singleLine=true, textStyle=TextStyle(color=fg,fontSize=15.sp), decorationBox={inner -> if(query.isEmpty()) Text("Search notes",color=muted); inner() })
                            if(query.isNotEmpty()) IconButton(onClick={query=""}, modifier=Modifier.size(24.dp)) { Icon(Icons.Default.Close,null,tint=muted) }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp), modifier=Modifier.horizontalScroll(rememberScrollState())) {
                            folders.forEach { f ->
                                FilterChip(selected=folder==f, onClick={folder=f}, label={Text(f)}, colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Color(0xFFCAD5FF), selectedLabelColor=Color(0xFF171923)))
                            }
                            FilterChip(selected=folder=="Archived", onClick={folder="Archived"}, label={Text("Archived")})
                            FilterChip(selected=folder=="Recently Deleted", onClick={folder="Recently Deleted"}, label={Text("Recently Deleted")})
                        }
                        Spacer(Modifier.height(8.dp))
                        val shown = notes.filter {
                            val inFolder = when(folder) {
                                "Archived" -> it.archived && !it.deleted
                                "Recently Deleted" -> it.deleted
                                else -> !it.archived && !it.deleted && (folder=="All Notes" || it.folder==folder)
                            }
                            inFolder && (query.isBlank() || it.title.contains(query,true) || it.body.contains(query,true) || it.tags.contains(query,true))
                        }.sortedWith(compareByDescending<Note>{it.pinned}.thenByDescending{it.updated})
                        if(shown.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment=Alignment.Center) {
                                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.StickyNote2, null, tint=muted, modifier=Modifier.size(44.dp))
                                    Spacer(Modifier.height(10.dp)); Text(if(query.isEmpty()) "Nothing here yet" else "No matching notes", color=muted)
                                    Text("Tap the compose button to create a note.", color=muted, fontSize=12.sp)
                                }
                            }
                        } else LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(11.dp), contentPadding=PaddingValues(vertical=8.dp)) {
                            items(shown, key={it.id}) { n ->
                                val scale by animateFloatAsState(1f, label="card")
                                Column(Modifier.fillMaxWidth().graphicsLayer(scaleX=scale,scaleY=scale).clip(RoundedCornerShape(22.dp)).background(glass).border(1.dp,Color.White.copy(.12f),RoundedCornerShape(22.dp)).clickable { selected=n.id }.padding(16.dp)) {
                                    Row(verticalAlignment=Alignment.CenterVertically) {
                                        Text(n.title.ifBlank { "Untitled" }, Modifier.weight(1f), color=fg, fontSize=17.sp, fontWeight=FontWeight.SemiBold, maxLines=1)
                                        if(n.pinned) Icon(Icons.Default.PushPin,null,tint=Color(0xFFB9C8FF),modifier=Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(n.body.ifBlank { "No additional text" }, color=muted, fontSize=13.sp, maxLines=3)
                                    Spacer(Modifier.height(10.dp))
                                    Row(verticalAlignment=Alignment.CenterVertically) {
                                        Text(SimpleDateFormat("MMM d · h:mm a",Locale.getDefault()).format(Date(n.updated)), color=muted, fontSize=11.sp)
                                        if(n.tags.isNotBlank()) { Text("  ·  #${n.tags}",color=muted,fontSize=11.sp) }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical=12.dp), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                            Text("${shown.size} notes", color=muted, fontSize=12.sp)
                            FloatingActionButton(onClick={ val n=Note(folder=if(folder=="All Notes"||folder=="Archived"||folder=="Recently Deleted") "All Notes" else folder); notes.add(0,n); selected=n.id; persist() }, containerColor=Color(0xFFCAD5FF), contentColor=Color(0xFF151721), shape=RoundedCornerShape(18.dp)) {
                                Icon(Icons.Default.Add, "New note")
                            }
                        }
                    }
                }
            }
        }
    }
    if(showFolderDialog) AlertDialog(onDismissRequest={showFolderDialog=false}, title={Text("Create folder")}, text={
        Column { OutlinedTextField(newFolder,{newFolder=it},label={Text("Folder name")}); Text("Choose a folder from the row on the home screen.",fontSize=12.sp) }
    }, confirmButton={TextButton(onClick={ if(newFolder.isNotBlank() && !folders.contains(newFolder)) folders=folders+newFolder; folder=newFolder; newFolder=""; showFolderDialog=false }) {Text("Create")}}, dismissButton={TextButton(onClick={showFolderDialog=false}) {Text("Cancel")}})
}

@Composable
fun NoteEditor(note: Note, fg: Color, muted: Color, glass: Brush, fontSize: Float,
               onBack:()->Unit, onChange:(Note)->Unit, onDelete:()->Unit) {
    var title by remember(note.id) { mutableStateOf(note.title) }
    var body by remember(note.id) { mutableStateOf(note.body) }
    var tags by remember(note.id) { mutableStateOf(note.tags) }
    var folder by remember(note.id) { mutableStateOf(note.folder) }
    var pinned by remember(note.id) { mutableStateOf(note.pinned) }
    var menu by remember { mutableStateOf(false) }
    fun update() = onChange(note.copy(title=title,body=body,tags=tags,folder=folder,pinned=pinned))
    Column(Modifier.fillMaxSize().background(Color.Transparent).padding(horizontal=18.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween, modifier=Modifier.fillMaxWidth()) {
            IconButton(onClick={update();onBack()}) { Icon(Icons.Default.ArrowBack,"Back",tint=fg) }
            Row {
                IconButton(onClick={pinned=!pinned; update()}) { Icon(if(pinned) Icons.Default.PushPin else Icons.Default.PushPin, "Pin", tint=if(pinned) Color(0xFFB9C8FF) else muted) }
                Box {
                    IconButton(onClick={menu=true}) { Icon(Icons.Default.MoreVert,"More",tint=fg) }
                    DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                        DropdownMenuItem(text={Text("Archive note")},onClick={menu=false;update();onChange(note.copy(title=title,body=body,tags=tags,folder=folder,pinned=pinned,archived=true));onBack()})
                        DropdownMenuItem(text={Text("Move to recently deleted")},onClick={menu=false;onDelete()})
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(glass).border(1.dp,Color.White.copy(.12f),RoundedCornerShape(16.dp)).horizontalScroll(rememberScrollState()).padding(4.dp), verticalAlignment=Alignment.CenterVertically) {
            @Composable fun tool(label:String, insert:String) {
                TextButton(onClick={body += insert;update()}, contentPadding=PaddingValues(horizontal=8.dp)) { Text(label,color=fg,fontWeight=FontWeight.Bold,fontSize=13.sp) }
            }
            tool("B","**text**"); tool("I","*text*"); tool("U","<u>text</u>"); tool("H1","\n# Heading\n")
            tool("•","\n- List item"); tool("☑","\n- [ ] Task"); tool("Table","\n| Column 1 | Column 2 |\n|---|---|\n| Cell | Cell |\n")
            tool("Link"," [link](https://)")
        }
        Spacer(Modifier.height(18.dp))
        BasicTextField(title,{title=it;update()},Modifier.fillMaxWidth(),textStyle=TextStyle(color=fg,fontSize=27.sp,fontWeight=FontWeight.Bold),decorationBox={inner->if(title.isEmpty())Text("Title",color=muted,fontSize=27.sp,fontWeight=FontWeight.Bold);inner()})
        Spacer(Modifier.height(12.dp))
        BasicTextField(body,{body=it;update()},Modifier.weight(1f).fillMaxWidth(),textStyle=TextStyle(color=fg,fontSize=fontSize.sp,lineHeight=(fontSize*1.55).sp),decorationBox={inner->if(body.isEmpty())Text("Start writing…",color=muted,fontSize=fontSize.sp);inner()})
        OutlinedTextField(tags,{tags=it;update()},Modifier.fillMaxWidth(),singleLine=true,label={Text("Tags (comma separated)")})
        Spacer(Modifier.height(10.dp))
        Text("Saved on this device",color=muted,fontSize=11.sp,modifier=Modifier.align(Alignment.CenterHorizontally).padding(bottom=12.dp))
    }
}

@Composable
fun SettingsScreen(theme:String,fontSize:Float,fg:Color,muted:Color,glass:Brush,
                   onTheme:(String)->Unit,onFont:(Float)->Unit,onBack:()->Unit,onExport:()->Unit,onImport:()->Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack) { Icon(Icons.Default.ArrowBack,"Back",tint=fg) }
            Text("Settings",fontSize=26.sp,fontWeight=FontWeight.Bold,color=fg)
        }
        Spacer(Modifier.height(20.dp))
        Text("APPEARANCE",color=muted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)
        Spacer(Modifier.height(10.dp))
        listOf("Liquid","AMOLED","Light").forEach { t ->
            Row(Modifier.fillMaxWidth().padding(vertical=5.dp).clip(RoundedCornerShape(16.dp)).background(glass).clickable { onTheme(t) }.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(t,Modifier.weight(1f),color=fg,fontWeight=FontWeight.Medium)
                if(theme==t) Icon(Icons.Default.CheckCircle, null,tint=Color(0xFFB9C8FF))
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("EDITOR FONT SIZE",color=muted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)
        Slider(value=fontSize,onValueChange=onFont,valueRange=14f..26f)
        Text("${fontSize.toInt()} sp",color=fg)
        Spacer(Modifier.height(22.dp))
        Text("DATA & BACKUP",color=muted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick=onExport,modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.FileUpload,null); Spacer(Modifier.width(8.dp)); Text("Export backup (JSON)") }
        OutlinedButton(onClick=onImport,modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.FileDownload,null); Spacer(Modifier.width(8.dp)); Text("Import JSON / text file") }
        Spacer(Modifier.height(20.dp))
        Text("NOTES. · Offline-first · Your notes stay on this device",color=muted,fontSize=12.sp)
    }
}
