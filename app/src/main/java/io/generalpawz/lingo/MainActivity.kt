package io.generalpawz.lingo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.delay

fun localTurkishVoice(voices: Set<Voice>?) = voices.orEmpty()
    .filter { !it.isNetworkConnectionRequired && it.locale.language == "tr" &&
        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
    .maxByOrNull { it.quality }

class MainActivity: ComponentActivity() {
    private val study by viewModels<Study>()
    private var voice: TextToSpeech? = null
    private var available by mutableStateOf(false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        voice=TextToSpeech(this) { status ->
            if(status==TextToSpeech.SUCCESS) {
                val local=localTurkishVoice(voice?.voices)
                if(local!=null) available=voice?.setVoice(local)==TextToSpeech.SUCCESS
                voice?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit
                    override fun onDone(id: String?) = Unit
                    @Deprecated("Required for older engines")
                    override fun onError(id: String?) = runOnUiThread {
                        if (!isDestroyed) {
                            available = false
                            study.say("Turkish audio unavailable. Check your offline voice.",
                                "Türkische Sprachausgabe nicht verfügbar. Prüfe die Offline-Stimme.")
                        }
                    }
                })
            }
        }
        setContent {
            val dark=isSystemInDarkTheme()
            MaterialTheme(colorScheme=if(dark) darkColorScheme(primary=Color(0xff83dbc7),
                background=Color(0xff101e1c),surface=Color(0xff1a2927),surfaceContainer=Color(0xff213330))
                else lightColorScheme(primary=Color(0xff006857),background=Color(0xfff8f6ef),
                    surface=Color.White,surfaceContainer=Color.White,secondaryContainer=Color(0xffc7efe2),
                    onSecondaryContainer=Color(0xff004638),onBackground=Color(0xff172d29))) {
                CompositionLocalProvider(OfflineVoice provides available, Speech provides { text ->
                    if(!available || voice?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"tr")==TextToSpeech.ERROR)
                        study.say("Install an offline Turkish voice in Android settings","Türkische Offline-Stimme in Android installieren")
                }) {
                    if(study.ready) study.App() else CircularProgressIndicator()
                }
            }
        }
    }
    override fun onDestroy() { voice?.shutdown(); super.onDestroy() }
}
val Speech=staticCompositionLocalOf<(String)->Unit> { {} }
val OfflineVoice=staticCompositionLocalOf { false }
@Composable fun Study.Audio(text: String) {
    val speak=Speech.current
    IconButton(onClick={speak(text)}) { Icon(Icons.AutoMirrored.Rounded.VolumeUp,t("Listen to ", "Anhören, ") + text) }
}
@Composable fun Panel(content: @Composable ColumnScope.()->Unit) {
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),tonalElevation=1.dp) {
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
@Composable fun Heading(text: String) {
    Text(text,Modifier.semantics { heading() },fontSize=25.sp,lineHeight=31.sp,fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold)
}
@Composable fun Label(text: String) {
    Text(text,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold,fontSize=13.sp)
}
@Composable fun Link(title: String, subtitle: String="", action: ()->Unit) {
    Surface(onClick=action,shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title,fontWeight=FontWeight.SemiBold)
                if(subtitle.isNotBlank()) Label(subtitle)
            }
            Icon(Icons.Rounded.ChevronRight,null)
        }
    }
}
@Composable fun Study.App() {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while(true) { delay(15000); now=System.currentTimeMillis() } }
    val due=p.cards.filter { !it.suspended && it.memory.due<=now }
    val labels=listOf(t("Home","Start"),t("Learn","Lernen"),t("Read","Lesen"),t("Explore","Bilder"),t("Cards","Karten"))
    val icons=listOf(Icons.Rounded.Home,Icons.Rounded.School,Icons.AutoMirrored.Rounded.MenuBook,Icons.Rounded.Landscape,Icons.Rounded.Style)
    var reviewLesson by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var placement by rememberSaveable { mutableStateOf(false) }
    val export=rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let { transfer(it,false) } }
    val restore=rememberLauncherForActivityResult(OpenDocument()) { it?.let { transfer(it,true) } }
    var confirm by remember { mutableStateOf(false) }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text(t("Replace local progress from backup?","Lernstand durch Sicherung ersetzen?"))},
        confirmButton={TextButton({confirm=false; restore.launch(arrayOf("application/json"))}) { Text(t("Choose file","Datei wählen")) }},
        dismissButton={TextButton({confirm=false}) { Text(t("Cancel","Abbrechen")) }})
    BackHandler(settings || placement || page!=0) { settings=false; placement=false; page=0 }
    val enlarged = LocalDensity.current.fontScale > 1.15f
    Scaffold(bottomBar={
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wideLabels = enlarged || maxWidth < 350.dp
            if (wideLabels) {
                ScrollableTabRow(selectedTabIndex = page, edgePadding = 0.dp,
                    modifier = Modifier.navigationBarsPadding()) {
                    labels.forEachIndexed { i, name ->
                        Tab(!settings && !placement && page == i,
                            { settings=false; placement=false; page=i },
                            text = { Text(name) }, icon = { Icon(icons[i], null) })
                    }
                }
            } else NavigationBar {
                labels.forEachIndexed { i,name ->
                    NavigationBarItem(!settings && !placement && page==i,{ settings=false; placement=false; page=i },
                        { Icon(icons[i],null) },label={Text(name,fontSize=11.sp)})
                }
            }
        }
    }) { inset ->
        key(page,settings,placement) {
            val scroll = rememberScrollState()
            if (page == 1) LaunchedEffect(p.unit) { scroll.scrollTo(0) }
            Column(Modifier.padding(inset).fillMaxSize().verticalScroll(scroll).padding(18.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Surface(shape=RoundedCornerShape(12.dp), color=Color(0xff064e45)) {
                        Image(painterResource(R.drawable.lingo_mark), null, Modifier.size(40.dp).padding(4.dp))
                    }
                    Spacer(Modifier.width(9.dp))
                    if (!enlarged) Text("lingo",fontSize=28.sp,fontWeight=FontWeight.Black,color=MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    val switchLabel=t("Switch to German","Auf Englisch wechseln")
                    TextButton({choose(!german)}, Modifier.semantics { contentDescription = switchLabel }) {
                        Text(if(german) "TR  →  DE" else "TR  →  EN")
                    }
                    IconButton({settings=!settings;placement=false}) { Icon(Icons.Rounded.Settings,t("Settings","Einstellungen")) }
                }
                when {
                    first -> {
                        Heading("Merhaba!")
                        Text("Learn Turkish · Türkisch lernen")
                        Link("English") { choose(false) }
                        Link("Deutsch") { choose(true) }
                    }
                    settings -> {
                        Heading(t("Your learning data","Deine Lerndaten"))
                        Link(t("Export backup","Sicherung erstellen")) { export.launch("lingo.json") }
                        Link(t("Restore backup","Sicherung laden")) { confirm=true }
                        Text(t("Your cards and progress stay on this device. Export before uninstalling.",
                            "Karten und Fortschritt bleiben auf diesem Gerät. Vor der Deinstallation sichern."))
                    }
                    placement -> Placement { placement=false;page=1 }
                    page==0 -> {
                        Heading("Merhaba!")
                        val index=p.nextGrammarUnit()
                        val topic=course.grammar[index]
                        Surface(color=Color(0xff07584d),contentColor=Color.White,shape=RoundedCornerShape(26.dp)) {
                            Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                                Text("TÜRKÇE    /    "+t("GRAMMAR","GRAMMATIK")+"  "+(index+1).toString().padStart(2,'0'),letterSpacing=2.sp,fontSize=12.sp)
                                Heading(title(topic.title))
                                Text(topic.examples.first().sentence, color=Color(0xffffd18a), fontSize=22.sp)
                                Text(title(topic.examples.first().translation))
                                LinearProgressIndicator(progress={p.grammarDone.size/36f},modifier=Modifier.fillMaxWidth(),color=Color(0xffffcc83),trackColor=Color(0xff397a6d))
                                Text("${p.grammarDone.size} / 36 "+t("grammar exercises","Grammatikaufgaben"))
                                Button({update(p.copy(unit=index));page=1},
                                    colors=ButtonDefaults.buttonColors(containerColor=Color(0xffbcf5dc),contentColor=Color(0xff073f29))) {
                                    Text(if(p.grammarRetry.isEmpty()) t("Study grammar","Grammatik lernen") else t("Try again","Noch einmal üben"))
                                }
                            }
                        }
                        p.weak.firstOrNull()?.let { id ->
                            Link(t("Review lesson","Lektion wiederholen"), title(course.units[id/3].lessons[id%3])) {
                                update(p.copy(unit=id/3)); reviewLesson=true; page=1
                            }
                        }
                        Link(t("Review cards","Karten üben"),"${due.size} "+t("due","fällig")+"  ·  ${p.cards.size} "+t("saved","gespeichert")) { page=4 }
                        Link(t("Continue reading","Weiterlesen"),"${p.read.size} / 36 · "+course.units[p.story/3].stories[p.story%3][0].take(36)) { page=2 }
                        Link(t("Find my level","Einstufungstest"),t("Optional · 12 questions","Optional · 12 Fragen")) { placement=true }
                        if(p.cards.isNotEmpty()) { Label(t("Recently saved","Zuletzt gespeichert")); p.cards.take(3).forEach { Text(it.tr+"  ·  "+it.answer(german)) } }
                    }
                    page==1 -> {
                        Learn(reviewLesson) { page=2 }
                        LaunchedEffect(Unit) { reviewLesson=false }
                    }
                    page==2 -> Reader { page=1 }
                    page==3 -> Explore()
                    else -> Cards(due)
                }
            }
        }
    }
}
