package com.learnenglish.app
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val bg=Color(0xFF10131D); private val panel=Color(0xFF1B2130); private val raised=Color(0xFF273248); private val mint=Color(0xFF65E0C0); private val ink=Color(0xFFF3F5FA); private val muted=Color(0xFFAAB3C5)
data class Lesson(val name:String,val level:String,val desc:String,val example:String,val rule:String,val question:String,val options:List<String>,val correct:Int)
data class Phrase(val text:String,val meaning:String,val example:String)
data class Scenario(val name:String,val prompt:String,val options:List<String>,val feedback:List<String>)
private val lessons=listOf(
 Lesson("Present Simple","A1","للعادات والحقائق والأشياء المتكررة.","I work every day. / She works in London.","مع he / she / it نضيف s للفعل. في النفي نستخدم doesn't وبعدها الفعل مصدر.","She ___ in London.",listOf("work","works","working"),1),
 Lesson("Present Continuous","A1","لحدث يحدث الآن أو لفترة مؤقتة.","I'm learning English right now.","am / is / are + verb-ing. لا نستخدمه عادةً للعادات الثابتة.","They ___ football now.",listOf("play","plays","are playing"),2),
 Lesson("Past Simple","A2","لحدث انتهى في الماضي.","I watched a film yesterday.","الفعل المنتظم يأخذ ed، وغير المنتظم له تصريف خاص: go → went.","We ___ to Cairo last week.",listOf("go","went","gone"),1),
 Lesson("Present Perfect","B1","يربط تجربة أو حدثًا سابقًا بالحاضر.","I've never been to Scotland.","have / has + past participle. من كلماته ever وnever وjust وalready وyet.","She has ___ finished.",listOf("yet","just","yesterday"),1),
 Lesson("Conditionals","B1","الجمل الشرطية تصف نتيجة مرتبطة بشرط.","If it rains, I'll stay at home.","First لاحتمال حقيقي، Second لخيال أو احتمال ضعيف، Third لشيء لم يحدث في الماضي.","If I had time, I ___ travel.",listOf("will","would","am"),1),
 Lesson("Reported Speech","B2","نقل كلام شخص آخر دون تكرار كلماته حرفيًا.","He said he was tired.","غالبًا نرجع الزمن خطوة للخلف ونعدّل الضمائر وظروف الزمان حسب السياق.","She said she ___ busy.",listOf("is","was","be"),1)
)
private val phrases=listOf(
 Phrase("I'm knackered","أنا مرهق جدًا","I've had a long day. I'm absolutely knackered."),
 Phrase("Fancy a cuppa?","تحب تشرب كوب شاي؟","I'm making tea. Fancy a cuppa?"),
 Phrase("I'm up for it","أنا موافق ومتحمس للفكرة","A film tonight? Yeah, I'm up for it."),
 Phrase("That rings a bell","الاسم أو الموضوع مألوف لي","Her name rings a bell, but I can't remember where from."),
 Phrase("Give me a hand","ساعدني","Could you give me a hand with this box?"),
 Phrase("The thing is…","الموضوع إن…","The thing is, I don't have enough time."),
 Phrase("I'm not fussed","مش فارقة معايا قوي","Tea or coffee? I'm not fussed."),
 Phrase("Sort it out","حلّ الموضوع","Don't worry. We'll sort it out."),
 Phrase("It slipped my mind","نسيت من غير قصد","Sorry, it completely slipped my mind.")
)
private val scenarios=listOf(
 Scenario("في كافيه بلندن","The barista asks: What can I get you?",listOf("I want coffee.","Could I have a flat white, please?","Give coffee to me."),listOf("مفهومة لكنها مباشرة. استخدم please ونبرة لطيفة.","ممتاز! طلب طبيعي ومهذب.","تركيب غير طبيعي في هذا الموقف.")),
 Scenario("التعارف لأول مرة","Someone asks: Are you from around here?",listOf("Yes, I live nearby.","I'm from Egypt, but I live nearby now.","Why do you ask?"),listOf("رد طبيعي وبسيط.","إجابة طبيعية وواضحة.","قد تبدو دفاعية بلا داعٍ.")),
 Scenario("مقابلة عمل","Could you tell me a bit about yourself?",listOf("I'm a maintenance electrician with practical experience.","I need this job because money.","Myself Ahmed and work technician."),listOf("إجابة قوية. أضف مثالًا عن خبرتك.","الأفضل شرح القيمة التي ستضيفها.","الأصح: I'm ... and I work as a technician."))
)
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{LearnApp()}}}
@Composable fun LearnApp(){
 val ctx=LocalContext.current;val prefs=remember{ctx.getSharedPreferences("learning",0)}
 var tab by remember{mutableIntStateOf(0)};var done by remember{mutableIntStateOf(prefs.getInt("done",0))}
 var lesson by remember{mutableStateOf<Lesson?>(null)};var scenario by remember{mutableStateOf<Scenario?>(null)}
 var phraseIndex by remember{mutableIntStateOf(0)};var fast by remember{mutableStateOf(false)};var tts by remember{mutableStateOf<TextToSpeech?>(null)}
 DisposableEffect(Unit){val e=TextToSpeech(ctx){s->if(s==TextToSpeech.SUCCESS)tts?.language=Locale.UK};tts=e;onDispose{e.stop();e.shutdown()}}
 MaterialTheme(colorScheme=darkColorScheme(primary=mint,background=bg,surface=panel,onSurface=ink)){Surface(Modifier.fillMaxSize(),color=bg){Column{
 if(lesson!=null)LessonPage(lesson!!,{lesson=null},{speak(tts,lesson!!.example)}){done++;prefs.edit().putInt("done",done).apply();lesson=null}
 else if(scenario!=null)ScenarioPage(scenario!!){scenario=null}
 else{
  Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("تعلم الإنجليزية",fontSize=23.sp,fontWeight=FontWeight.Bold,color=ink);Text("رحلتك نحو الإنجليزية الطبيعية",fontSize=12.sp,color=muted)};Text("🇬🇧 UK",color=mint,fontWeight=FontWeight.Bold)}
  when(tab){0->Today(done){lesson=it};1->Pronunciation({speak(tts,it)},fast){fast=!fast};2->PhraseScreen(phraseIndex,{phraseIndex=(phraseIndex+1)%phrases.size}){speak(tts,it)};3->Tutor{scenario=it};else->Basics{lesson=it}}
  NavigationBar(containerColor=panel){val names=listOf("اليوم","النطق","التعبيرات","المحادثة","الجرامر");val icons=listOf(Icons.Default.Home,Icons.Default.GraphicEq,Icons.Default.Forum,Icons.Default.Chat,Icons.Default.MenuBook);names.forEachIndexed{i,n->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Icon(icons[i],null)},label={Text(n,fontSize=10.sp)},colors=NavigationBarItemDefaults.colors(selectedIconColor=mint,selectedTextColor=mint,indicatorColor=raised,unselectedIconColor=muted,unselectedTextColor=muted))}}
 }
 }}}
}
@Composable private fun Today(done:Int,open:(Lesson)->Unit){LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=16.dp)){
 item{Column(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(22.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("YOUR DAILY ENGLISH",color=mint,fontSize=11.sp,fontWeight=FontWeight.Bold);Text("خطوة صغيرة كل يوم،\nفرق كبير في كلامك.",color=ink,fontSize=25.sp,fontWeight=FontWeight.Bold);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Stat("🔥 1 يوم","استمرار");Stat(done.toString(),"دروس مكتملة");Stat("A1–C2","المستويات")};Button(onClick={open(lessons.first())},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=mint,contentColor=bg)){Text("ابدأ اختبار تحديد المستوى")}}}
 item{Heading("خطة اليوم","استماع ← نطق ← تعبيرات ← محادثة")}
 items(listOf("استماع سريع","نطق وربط الكلمات","تعبير طبيعي جديد","موقف محادثة")){Row(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(14.dp)).padding(14.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.CheckCircleOutline,null,tint=mint);Spacer(Modifier.width(12.dp));Text(it,color=ink,modifier=Modifier.weight(1f));Text("10 د",color=muted,fontSize=12.sp)}}
 item{Heading("ابدأ من هنا","دروس متدرجة بمستويات CEFR")};items(lessons.take(3)){LessonRow(it){open(it)}}
 item{Heading("خريطة المهارات","مؤشر مبدئي يتطور مع التدريب")}
 item{Column(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(16.dp)).padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){listOf("النطق" to .25f,"الاستماع" to .32f,"التعبيرات" to .4f,"الجرامر" to .35f,"الطلاقة" to .18f).forEach{(n,v)->Column{Row{Text(n,color=ink,modifier=Modifier.weight(1f));Text((v*100).toInt().toString()+"%",color=mint)};LinearProgressIndicator(progress={v},modifier=Modifier.fillMaxWidth(),color=mint,trackColor=raised)}}}}
}}
@Composable private fun Pronunciation(speak:(String)->Unit,fast:Boolean,toggle:()->Unit){val words=listOf("/ɪ/ · ship","/iː/ · sheep","/æ/ · cat","/ʌ/ · cut","/θ/ · think","/ð/ · this","/v/ · very","/w/ · water");LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(11.dp),contentPadding=PaddingValues(bottom=16.dp)){
 item{Heading("مختبر النطق","الأصوات البريطانية وIPA وConnected Speech")};item{Text("British English 🇬🇧",color=mint,fontWeight=FontWeight.Bold)}
 items(words){w->Row(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(14.dp)).padding(14.dp),verticalAlignment=Alignment.CenterVertically){Text(w,color=ink,fontSize=19.sp,modifier=Modifier.weight(1f));IconButton(onClick={speak(w.substringAfter("·").trim())}){Icon(Icons.Default.VolumeUp,null,tint=mint)}}}
 item{Button(onClick=toggle,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=raised)){Icon(Icons.Default.Headphones,null);Text(if(fast)" إخفاء Fast Ear" else " تحدي Fast Ear")}}
 if(fast)item{FastEar(speak)}
 item{Text("Shadowing: اسمع المثال ثم كرره. الصوت يعتمد على محرك النطق البريطاني المتاح على جهازك.",color=muted,fontSize=12.sp)}
}}
@Composable private fun FastEar(speak:(String)->Unit){val sentence="What are you up to this weekend?";var answer by remember{mutableStateOf("")};var checked by remember{mutableStateOf(false)};Column(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(16.dp)).padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("FAST EAR · LISTEN & TYPE",color=mint,fontWeight=FontWeight.Bold);Text("اسمع واكتب الجملة اللي التقطتها.",color=ink);Button(onClick={speak(sentence);checked=false},colors=ButtonDefaults.buttonColors(containerColor=raised)){Icon(Icons.Default.PlayArrow,null);Text(" تشغيل الجملة")};OutlinedTextField(answer,{answer=it;checked=false},modifier=Modifier.fillMaxWidth(),label={Text("اكتب هنا")});Button(onClick={checked=true},colors=ButtonDefaults.buttonColors(containerColor=mint,contentColor=bg)){Text("تحقق")};if(checked)Text(if(answer.trim().equals(sentence,true))"ممتاز! إجابة صحيحة." else "الإجابة: "+sentence,color=mint)}}
@Composable private fun PhraseScreen(index:Int,next:()->Unit,speak:(String)->Unit){val p=phrases[index];LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=16.dp)){
 item{Heading("موسوعة الكلام الطبيعي","تعبيرات بريطانية ويومية بدل الترجمة الحرفية")}
 item{Column(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(22.dp)).padding(19.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text(p.text,color=ink,fontSize=28.sp,fontWeight=FontWeight.Bold);Text(p.meaning,color=mint,fontSize=18.sp);Text("مثال طبيعي",color=muted);Text(p.example,color=ink,fontSize=17.sp);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={speak(p.text)}){Icon(Icons.Default.VolumeUp,null);Text(" اسمع")};Button(onClick=next,colors=ButtonDefaults.buttonColors(containerColor=mint,contentColor=bg)){Text("التعبير التالي")}}}}
 item{Heading("بنك التعبيرات","راجعها وكررها بصوتك")};items(phrases){x->Column(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(12.dp)).padding(13.dp)){Text(x.text,color=ink,fontWeight=FontWeight.SemiBold);Text(x.meaning,color=muted,fontSize=12.sp)}}
}}
@Composable private fun Tutor(open:(Scenario)->Unit){var key by remember{mutableStateOf("")};var msg by remember{mutableStateOf("")};var reply by remember{mutableStateOf("أهلًا! اكتب بالإنجليزية وسأصحح لك وأشرح بالمصري. أضف مفتاح Gemini للرد الفعلي.")};var loading by remember{mutableStateOf(false)};val scope=rememberCoroutineScope();LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=18.dp)){
 item{Heading("المدرس الذكي","محادثة نصية وتصحيح باللغة المصرية")}
 item{Column(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(16.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("مفتاح Gemini API",color=mint,fontWeight=FontWeight.Bold);Text("أدخل مفتاحك الشخصي. لا تشاركه مع أي شخص.",color=muted,fontSize=11.sp);OutlinedTextField(key,{key=it},modifier=Modifier.fillMaxWidth(),label={Text("API Key")},singleLine=true)}}
 item{Column(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(16.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("المدرس",color=mint,fontWeight=FontWeight.Bold);Text(reply,color=ink);OutlinedTextField(msg,{msg=it},modifier=Modifier.fillMaxWidth(),label={Text("Write in English…")});Button(onClick={if(key.isBlank()||msg.isBlank()){reply="اكتب رسالتك وأضف مفتاح Gemini API أولًا."}else{val q=msg;msg="";loading=true;scope.launch{reply=try{gemini(key.trim(),q)}catch(e:Exception){"تعذر الاتصال: "+(e.message?:"تحقق من الإنترنت والمفتاح")};loading=false}},enabled=!loading,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=mint,contentColor=bg)){if(loading)CircularProgressIndicator(Modifier.size(18.dp),color=bg)else Text("إرسال للمدرس")}}}
 item{Heading("محاكي المواقف","اختار موقفًا وجرّب ردك")};items(scenarios){s->Row(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(14.dp)).clickable{open(s)}.padding(15.dp),verticalAlignment=Alignment.CenterVertically){Text(s.name,color=ink,modifier=Modifier.weight(1f));Icon(Icons.Default.ChevronRight,null,tint=mint)}}
}}
@Composable private fun ScenarioPage(s:Scenario,back:()->Unit){var choice by remember{mutableIntStateOf(-1)};Column(Modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){Text("‹ رجوع",color=mint,modifier=Modifier.clickable{back()});Text(s.name,color=ink,fontSize=26.sp,fontWeight=FontWeight.Bold);Text("الموقف",color=mint,fontWeight=FontWeight.Bold);Text(s.prompt,color=ink,fontSize=18.sp);Text("اختار أنسب رد:",color=muted);s.options.forEachIndexed{i,c->Card(onClick={choice=i},colors=CardDefaults.cardColors(containerColor=if(choice==i)raised else panel),modifier=Modifier.fillMaxWidth()){Text(c,Modifier.padding(15.dp),color=ink)}};if(choice>=0)Text(s.feedback[choice],color=mint,fontSize=16.sp)}}
@Composable private fun Basics(open:(Lesson)->Unit){LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(11.dp),contentPadding=PaddingValues(bottom=18.dp)){item{Heading("الأساسيات والجرامر","من A1 حتى B2 كبداية للمنهج")};item{Text("كل درس فيه شرح بالمصري، أمثلة، سؤال تفاعلي وتصحيح فوري. المنهج قابل للإضافة والتوسع.",color=muted,fontSize=13.sp)};items(lessons){LessonRow(it){open(it)}};item{Heading("مستويات CEFR","خريطة المستويات الستة")};items(listOf("A1 · مبتدئ","A2 · أساسي","B1 · متوسط","B2 · فوق المتوسط","C1 · متقدم","C2 · إتقان")){Text(it,Modifier.fillMaxWidth().background(panel,RoundedCornerShape(12.dp)).padding(14.dp),color=ink)}}}
@Composable private fun LessonPage(l:Lesson,back:()->Unit,speak:()->Unit,complete:()->Unit){var answer by remember(l.name){mutableIntStateOf(-1)};Column(Modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("‹ رجوع",color=mint,modifier=Modifier.clickable{back()});Text(l.level,color=mint,fontWeight=FontWeight.Bold);Text(l.name,color=ink,fontSize=27.sp,fontWeight=FontWeight.Bold);Text(l.desc,color=ink,fontSize=16.sp);Text("مثال",color=mint,fontWeight=FontWeight.Bold);Text(l.example,color=ink,fontSize=18.sp);OutlinedButton(onClick=speak){Icon(Icons.Default.VolumeUp,null);Text(" اسمع المثال")};Text("الشرح بالمصري",color=mint,fontWeight=FontWeight.Bold);Text(l.rule,color=ink);HorizontalDivider(color=raised);Text(l.question,color=ink,fontSize=18.sp,fontWeight=FontWeight.SemiBold);l.options.forEachIndexed{i,c->Card(onClick={answer=i},colors=CardDefaults.cardColors(containerColor=if(answer==i)raised else panel),modifier=Modifier.fillMaxWidth()){Text(c,Modifier.padding(13.dp),color=ink)}};if(answer>=0)Text(if(answer==l.correct)"إجابة صحيحة! ممتاز 👏" else "مش دي الإجابة. راجع القاعدة وحاول تاني.",color=if(answer==l.correct)mint else Color(0xFFFFB86B));Button(onClick=complete,enabled=answer==l.correct,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=mint,contentColor=bg)){Text("إكمال الدرس وحفظ التقدم")}}}
@Composable private fun LessonRow(l:Lesson,open:()->Unit){Row(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(14.dp)).clickable{open()}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Text(l.level,color=mint,fontWeight=FontWeight.Bold,modifier=Modifier.width(45.dp));Column(Modifier.weight(1f)){Text(l.name,color=ink,fontWeight=FontWeight.SemiBold);Text("شرح + مثال + اختبار",color=muted,fontSize=11.sp)};Icon(Icons.Default.ChevronRight,null,tint=mint)}}
@Composable private fun Heading(a:String,b:String){Column{Text(a,color=ink,fontSize=19.sp,fontWeight=FontWeight.Bold);Text(b,color=muted,fontSize=11.sp)}}
@Composable private fun Stat(a:String,b:String){Column(Modifier.background(raised,RoundedCornerShape(12.dp)).padding(horizontal=10.dp,vertical=8.dp)){Text(a,color=ink,fontWeight=FontWeight.Bold);Text(b,color=muted,fontSize=10.sp)}}
private fun speak(t:TextToSpeech?,s:String){t?.language=Locale.UK;t?.speak(s,TextToSpeech.QUEUE_FLUSH,null,"english-practice")}
private suspend fun gemini(key:String,text:String):String=withContext(Dispatchers.IO){val u=URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key="+key);val c=(u.openConnection() as HttpURLConnection).apply{requestMethod="POST";connectTimeout=20000;readTimeout=30000;doOutput=true;setRequestProperty("Content-Type","application/json")};try{val prompt="You are a friendly British English tutor for an Egyptian Arabic-speaking learner. Reply in simple British English, then explain mistakes in Egyptian Arabic. Correct the sentence, show a natural alternative and give one short practice prompt.";val body=JSONObject().put("system_instruction",JSONObject().put("parts",JSONArray().put(JSONObject().put("text",prompt)))).put("contents",JSONArray().put(JSONObject().put("role","user").put("parts",JSONArray().put(JSONObject().put("text",text)))));c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))};val stream=if(c.responseCode in 200..299)c.inputStream else c.errorStream;val raw=stream.bufferedReader().use{it.readText()};if(c.responseCode !in 200..299)error("HTTP "+c.responseCode+": "+raw);JSONObject(raw).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")}finally{c.disconnect()}}
