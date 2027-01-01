package com.shalu.assistant.ui
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

private data class LoanLender(val name:String,val website:String,val note:String,val category:String)
private data class LoanRate(val rate:Double?,val checkedAtMillis:Long,val manual:Boolean)
private val loanLenders=listOf(
 LoanLender("State Bank of India","https://sbi.co.in/web/personal-banking/loans/home-loans","Official home-loan information","Public"),
 LoanLender("Indian Bank","https://www.indianbank.in","Official loan products and branch support","Public"),
 LoanLender("HDFC Bank","https://www.hdfcbank.com/personal/borrow/popular-loans/home-loan","Official home-loan information","Private"),
 LoanLender("ICICI Bank","https://www.icicibank.com/personal-banking/loans/home-loan","Official home-loan information","Private"),
 LoanLender("Axis Bank","https://www.axisbank.com/retail/loans/home-loan","Official home-loan information","Private"),
 LoanLender("Canara Bank","https://canarabank.com","Official loan products and branch support","Public"),
 LoanLender("Bank of Baroda","https://www.bankofbaroda.in/personal-banking/loans/home-loan","Official home-loan information","Public"),
 LoanLender("Union Bank of India","https://www.unionbankofindia.co.in","Official loan products and branch support","Public"),
 LoanLender("LIC Housing Finance","https://www.lichousing.com","Official housing-finance information","Housing")
)
private fun inr(value:Double):String=NumberFormat.getCurrencyInstance(Locale("en","IN")).format(value)

/** Best-effort HTML extraction; PDF/JS-only pages remain manual rather than guessed. */
private fun fetchOfficialRate(pageUrl:String):Double?{
 val connection=(URL(pageUrl).openConnection() as HttpURLConnection).apply{
  requestMethod="GET";connectTimeout=12000;readTimeout=15000;instanceFollowRedirects=true
  setRequestProperty("User-Agent","SHALU-Android/1.1")
  setRequestProperty("Accept","text/html,application/xhtml+xml,text/plain")
 }
 return try{
  if(connection.responseCode !in 200..299)return null
  val type=connection.contentType.orEmpty().lowercase()
  if(!type.contains("html")&&!type.contains("text"))return null
  val html=connection.inputStream.bufferedReader(Charsets.UTF_8).use{it.readText().take(1_500_000)}
  val text=html.replace(Regex("(?is)<script[^>]*>.*?</script>")," ")
   .replace(Regex("(?is)<style[^>]*>.*?</style>")," ")
   .replace(Regex("(?is)<[^>]+>")," ").replace("&nbsp;"," ").replace("&amp;"," ")
   .replace(Regex("\\s+")," ")
  val lower=text.lowercase()
  val start=listOf("home loan","housing loan","plot loan").map{lower.indexOf(it)}.filter{it>=0}.minOrNull()?:return null
  val relevant=text.substring(start,minOf(text.length,start+2000))
  Regex("""(?<![\d.])(\d{1,2}(?:\.\d{1,2})?)\s*%""").findAll(relevant)
   .mapNotNull{it.groupValues.getOrNull(1)?.toDoubleOrNull()}.firstOrNull{it in 5.0..25.0}
 }catch(_:Exception){null}finally{connection.disconnect()}
}

@Composable
fun BankLoanDirectory(){
 val context=LocalContext.current;val scope=rememberCoroutineScope()
 val rates=remember{mutableStateMapOf<String,LoanRate>()}
 var plotPrice by remember{mutableStateOf("")}
 var monthlyIncome by remember{mutableStateOf("")}
 var existingEmis by remember{mutableStateOf("")}
 var annualRate by remember{mutableStateOf("9.0")}
 var tenureYears by remember{mutableStateOf("20")}
 var lenderFilter by remember{mutableStateOf("All")}
 var selectedLender by remember{mutableStateOf(loanLenders.first().name)}
 var refreshing by remember{mutableStateOf(false)}
 var refreshSummary by remember{mutableStateOf("Rates are indicative; confirm the exact offer with the lender.")}

 LaunchedEffect(Unit){
  val prefs=context.getSharedPreferences("shalu_lender_rates",Context.MODE_PRIVATE)
  loanLenders.forEach{lender->
   val stored=prefs.getFloat("${lender.name}_rate",Float.NaN)
   val checked=prefs.getLong("${lender.name}_checked",0L)
   if(!stored.isNaN()||checked>0L)rates[lender.name]=LoanRate(
    if(stored.isNaN())null else stored.toDouble(),checked,prefs.getBoolean("${lender.name}_manual",false))
  }
  rates[selectedLender]?.rate?.let{annualRate=it.toString()}
 }
 fun persistRate(lender:LoanLender,value:LoanRate){
  rates[lender.name]=value
  val edit=context.getSharedPreferences("shalu_lender_rates",Context.MODE_PRIVATE).edit()
   .putLong("${lender.name}_checked",value.checkedAtMillis).putBoolean("${lender.name}_manual",value.manual)
  if(value.rate!=null)edit.putFloat("${lender.name}_rate",value.rate.toFloat())
  edit.apply()
 }
 val price=plotPrice.toDoubleOrNull()?.coerceAtLeast(0.0)?:0.0
 val income=monthlyIncome.toDoubleOrNull()?.coerceAtLeast(0.0)?:0.0
 val obligations=existingEmis.toDoubleOrNull()?.coerceAtLeast(0.0)?:0.0
 val rate=(annualRate.toDoubleOrNull()?:0.0).coerceIn(0.0,40.0)/1200.0
 val months=(tenureYears.toIntOrNull()?:0).coerceIn(1,30)*12
 val affordableEmi=(income*0.5-obligations).coerceAtLeast(0.0)
 val affordabilityLoan=if(rate==0.0)affordableEmi*months else affordableEmi*(1.0-(1.0+rate).pow(-months))/rate
 val eligibleLoan=minOf(price,affordabilityLoan).coerceAtLeast(0.0)
 val estimatedEmi=if(eligibleLoan==0.0)0.0 else if(rate==0.0)eligibleLoan/months else eligibleLoan*rate/(1.0-(1.0+rate).pow(-months))

 Column(verticalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth()){
  Text("Bank Loan Directory & Eligibility",style=MaterialTheme.typography.titleLarge)
  Text("Refresh published information from lender websites. Pages that block automated reading or publish rates only in PDFs remain available for manual entry.",style=MaterialTheme.typography.bodySmall)
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
   listOf("All","Public","Private","Housing").forEach{filter->
    androidx.compose.material3.FilterChip(selected=lenderFilter==filter,onClick={lenderFilter=filter},label={Text(filter)})
   }
  }
  Button(enabled=!refreshing,onClick={
   scope.launch{
    refreshing=true;refreshSummary="Checking official lender pages…"
    try{
     val checkedAt=System.currentTimeMillis()
     val results=coroutineScope{loanLenders.map{lender->async(Dispatchers.IO){
      lender to runCatching{fetchOfficialRate(lender.website)}.getOrNull()
     }}.awaitAll()}
     var parsed=0
     results.forEach{(lender,found)->
      val previous=rates[lender.name]
      val next=if(found!=null){parsed++;LoanRate(found,checkedAt,false)}
       else LoanRate(previous?.rate,checkedAt,previous?.manual==true)
      persistRate(lender,next)
     }
     rates[selectedLender]?.rate?.let{annualRate=it.toString()}
     refreshSummary="Checked ${loanLenders.size} official pages • ${parsed} rate(s) extracted • ${loanLenders.size-parsed} need manual confirmation."
    }finally{refreshing=false}
   }
  },modifier=Modifier.fillMaxWidth()){Text(if(refreshing)"Refreshing official rates…" else "↻ Refresh lender rates")}
  Text(refreshSummary,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)

  loanLenders.filter{lenderFilter=="All"||it.category==lenderFilter}.forEach{lender->
   val current=rates[lender.name]
   Card(shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth()){
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
     Text(lender.name,style=MaterialTheme.typography.titleMedium)
     Text(lender.note,style=MaterialTheme.typography.bodySmall)
     Text(current?.rate?.let{"Indicative rate: ${"%.2f".format(Locale.US,it)}% p.a."}
      ?:"Rate not reliably extracted • enter a lender quote manually.",style=MaterialTheme.typography.bodyMedium)
     current?.let{
      Text((if(it.manual)"Manual fallback" else "Official page check")+
       if(it.checkedAtMillis>0L)" • Last checked: ${DateFormat.getDateTimeInstance().format(Date(it.checkedAtMillis))}" else "",
       style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)
     }
     Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
      OutlinedButton(onClick={selectedLender=lender.name;current?.rate?.let{annualRate=it.toString()}}){
       Text(if(selectedLender==lender.name)"Selected" else "Use rate")
      }
      OutlinedButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(lender.website)))}){
       Text("Official site")
      }
     }
    }
   }
  }
  Card(shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth()){
   Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
    Text("Common document checklist",style=MaterialTheme.typography.titleMedium)
    listOf("PAN and identity/address proof","Income proof: salary slips or ITR / business income records",
     "Recent bank statements and existing loan details","Plot sale agreement / allotment and payment receipts",
     "DTCP / layout approval and title documents","Encumbrance certificate and property tax records, where applicable"
    ).forEach{Text("☐ $it",style=MaterialTheme.typography.bodySmall)}
   }
  }
  Text("Plot loan estimate • Selected lender: $selectedLender",style=MaterialTheme.typography.titleMedium)
  OutlinedTextField(plotPrice,{plotPrice=it.filter{c->c.isDigit()||c=='.'}},label={Text("Plot price (₹)")},modifier=Modifier.fillMaxWidth())
  OutlinedTextField(monthlyIncome,{monthlyIncome=it.filter{c->c.isDigit()||c=='.'}},label={Text("Monthly income (₹)")},modifier=Modifier.fillMaxWidth())
  OutlinedTextField(existingEmis,{existingEmis=it.filter{c->c.isDigit()||c=='.'}},label={Text("Existing monthly EMIs (₹)")},modifier=Modifier.fillMaxWidth())
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedTextField(annualRate,{annualRate=it.filter{c->c.isDigit()||c=='.'}},label={Text("Annual interest % (manual editable)")},modifier=Modifier.weight(1f))
   OutlinedTextField(tenureYears,{tenureYears=it.filter(Char::isDigit).take(2)},label={Text("Years")},modifier=Modifier.weight(1f))
  }
  OutlinedButton(enabled=annualRate.toDoubleOrNull()?.let{it in 5.0..25.0}==true,onClick={
   persistRate(loanLenders.first{it.name==selectedLender},LoanRate(annualRate.toDouble(),System.currentTimeMillis(),true))
   refreshSummary="Manual indicative rate saved for $selectedLender."
  },modifier=Modifier.fillMaxWidth()){Text("Save manual rate for $selectedLender")}
  Card{Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
   Text("Estimated eligible loan: ${inr(eligibleLoan)}",style=MaterialTheme.typography.titleMedium)
   Text("Estimated EMI: ${inr(estimatedEmi)} / month")
   Text("Affordability assumes total EMIs up to 50% of stated monthly income. Actual lender FOIR, LTV, property valuation, credit profile, fees and approval may differ.",style=MaterialTheme.typography.bodySmall)
  }}
  Button(enabled=eligibleLoan>0.0,onClick={
   val summary="KEVRIKA PROPERTIES • Indicative plot-loan estimate\nLender: $selectedLender\nPlot price: ${inr(price)}\nMonthly income: ${inr(income)}\nExisting EMIs: ${inr(obligations)}\nAssumed rate: ${annualRate}%\nTenure: $tenureYears years\nEstimated eligible loan: ${inr(eligibleLoan)}\nEstimated EMI: ${inr(estimatedEmi)}\nThis is an estimate only, not a loan sanction or guarantee."
   val send=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,summary)}
   context.startActivity(Intent.createChooser(send,"Share loan estimate"))
  },modifier=Modifier.fillMaxWidth()){Text("Share estimate")}
  Text("All rates and calculator outputs are indicative estimates, not offers or loan sanctions. Official-page parsing is best-effort; verify the exact current rate, fees, tenure, LTV and plot eligibility with the lender before committing.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)
 }
}
