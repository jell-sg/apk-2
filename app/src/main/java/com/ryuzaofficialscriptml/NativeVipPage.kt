package com.ryuzaofficialscriptml

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

/** Native views only. All price, payment approval and entitlement decisions belong to the server. */
internal class NativeVipPage(
    private val activity: Activity,
    private val english: Boolean,
    private val api: (String, JSONObject) -> JSONObject,
    private val read: (String) -> JSONObject,
    private val image: (String, ImageView) -> Unit,
    private val whatsapp: (String) -> Unit,
    private val install: (File) -> Unit,
    private val allowed: () -> Boolean
) {
    private val blue = Color.rgb(118,177,255)
    private val bg = Color.rgb(9,15,24)
    private val surface = Color.rgb(21,33,51)
    private val muted = Color.rgb(163,181,204)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val content = column()
    val view = ScrollView(activity).apply { setBackgroundColor(bg); isFillViewport = true; addView(content) }
    private val list = column()
    private val status = text("",12f,muted)
    private var busy = false
    private var closed = false
    private var ordersMode = false
    private var lastSnapshot = ""
    private var lastMode: Boolean? = null
    private val poll = object : Runnable { override fun run() { if(closed)return; if(view.isShown && activity.hasWindowFocus() && allowed()) refresh(); main.postDelayed(this,20000L) } }
    private val plans = listOf("1","7","30","90","permanent")
    private fun l(id:String,en:String)=if(english) en else id
    private fun dp(v:Int)=(v*activity.resources.displayMetrics.density+0.5f).toInt()
    private fun rounded(color:Int)=GradientDrawable().apply {setColor(color);cornerRadius=dp(16).toFloat()}
    private fun column()=LinearLayout(activity).apply {orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(8),dp(10),dp(8))}
    private fun text(s:String,size:Float=14f,color:Int=Color.WHITE)=TextView(activity).apply {text=s;textSize=size;setTextColor(color);setPadding(dp(2),dp(5),dp(2),dp(5))}
    private fun button(s:String,action:()->Unit)=Button(activity).apply {text=s;isAllCaps=false;setTextColor(Color.WHITE);background=rounded(Color.rgb(37,82,150));minHeight=dp(46);setOnClickListener {if(!busy && allowed())action()}}
    private fun add(parent:LinearLayout,child:View) {parent.addView(child,LinearLayout.LayoutParams(-1,-2).apply {topMargin=dp(7)})}
    private fun card()=column().apply {background=rounded(surface)}
    private fun money(n:Long)="Rp"+String.format(Locale("id","ID"),"%,d",n)
    private fun duration(p:String)=if(p=="permanent")l("Selamanya","Permanent") else "$p "+l("hari","days")
    private fun entries(o:JSONObject)=o.keys().asSequence().toList().mapNotNull {k->o.optJSONObject(k)?.let {k to it}}
    private fun photo(url:String,height:Int,fit:Boolean=false)=ImageView(activity).apply {layoutParams=LinearLayout.LayoutParams(-1,dp(height));scaleType=if(fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP; if(url.startsWith("https://"))image(url,this)}
    private fun images(p:JSONObject):List<String> {val a=p.optJSONArray("images") ?: return emptyList();return (0 until minOf(4,a.length())).map {a.optString(it)}.filter {it.startsWith("https://")}}
    private fun field(h:String)=EditText(activity).apply {hint=h;setSingleLine();setTextColor(Color.WHITE);setHintTextColor(muted)}
    private fun popup(title:String,body:LinearLayout):AlertDialog=AlertDialog.Builder(activity).setTitle(title).setView(ScrollView(activity).apply {addView(body)}).setNegativeButton(l("Tutup","Close"),null).create().apply {show()}
    private fun <T> work(task:()->T,done:(T)->Unit) {
        if(busy||closed||!allowed())return
        busy=true;status.text=l("Memuat…","Working…")
        worker.execute {val result=runCatching(task);main.post {busy=false;if(closed||activity.isFinishing||activity.isDestroyed||!allowed())return@post;status.text="";result.fold({done(it)},{status.text=it.message?:l("Gagal","Request failed");Toast.makeText(activity,status.text,Toast.LENGTH_LONG).show()})}}
    }
    init {
        add(content,text("VIP ARSENAL",28f,blue).apply {setTypeface(null,Typeface.BOLD)})
        add(content,text(l("Koleksi eksklusif • Pembayaran QRIS","Exclusive collection • QRIS payments"),14f,muted))
        val row=LinearLayout(activity).apply {orientation=LinearLayout.HORIZONTAL}
        listOf(l("Katalog","Collection") to false,l("Pesanan saya","My orders") to true).forEach { (title,mode)->row.addView(button(title){ordersMode=mode;refresh()},LinearLayout.LayoutParams(0,dp(48),1f))}
        add(content,row);add(content,button(l("Segarkan","Refresh")){refresh()});add(content,status);add(content,list)
        main.postDelayed(poll,20000L)
    }
    fun close(){closed=true;main.removeCallbacksAndMessages(null);worker.shutdownNow()}
    fun refresh(){val mode=ordersMode;work({read(if(mode)"orders" else "vipCatalog")}) {data->val snapshot=data.toString();if(mode!=lastMode||snapshot!=lastSnapshot){lastMode=mode;lastSnapshot=snapshot;if(mode)renderOrders(data) else renderCatalog(data)}}}
    private fun renderCatalog(data:JSONObject){
        list.removeAllViews();val products=entries(data).filter{it.second.optBoolean("active")}
        if(products.isEmpty())add(list,text(l("Belum ada skin VIP aktif.","No active VIP skins yet."),14f,muted))
        products.forEach {(id,p)->val c=card();images(p).firstOrNull()?.let{c.addView(photo(it,180))};add(c,text(p.optString("name"),20f,blue));add(c,text(p.optString("description"),13f,muted));val prices=p.optJSONObject("prices")?:JSONObject();add(c,text(l("Mulai ","From ")+money(plans.map{prices.optLong(it,Long.MAX_VALUE)}.minOrNull()?:0),17f));add(c,button("Preview"){preview(id,p)});add(c,button(l("Beli sekarang","Buy now")){checkout(id,p)});add(c,button(l("Verifikasi serial VIP","Verify VIP key")){redeem(id,p.optString("name"))});add(list,c)}
    }
    private fun preview(id:String,p:JSONObject){val body=column();body.setBackgroundColor(bg);val urls=images(p);if(urls.isNotEmpty()){var index=0;val target=photo(urls[0],260,true);body.addView(target);add(body,button(l("Gambar berikutnya","Next image")){index=(index+1)%urls.size;target.setImageDrawable(null);image(urls[index],target)})};add(body,text(p.optString("description")));val dialog=popup(p.optString("name"),body);add(body,button(l("Beli sekarang","Buy now")){dialog.dismiss();checkout(id,p)})}
    private fun checkout(id:String,p:JSONObject){val body=column();body.setBackgroundColor(bg);val name=field(l("Nama pelanggan","Customer name"));val contact=field(l("WhatsApp / kontak","WhatsApp / contact"));val selector=Spinner(activity);val prices=p.optJSONObject("prices")?:JSONObject();selector.adapter=ArrayAdapter(activity,android.R.layout.simple_spinner_dropdown_item,plans.map{duration(it)+" · "+money(prices.optLong(it))});add(body,selector);add(body,name);add(body,contact);val dialog=popup(p.optString("name"),body);add(body,button(l("Buat pesanan QRIS","Create QRIS order")){val n=name.text.toString().trim();val c=contact.text.toString().trim();if(n.isEmpty()||c.isEmpty()){Toast.makeText(activity,l("Isi nama dan kontak","Enter name and contact"),Toast.LENGTH_SHORT).show();return@button};val plan=plans[selector.selectedItemPosition.coerceIn(0,4)];work({api("vipCreateOrder",JSONObject().put("productId",id).put("plan",plan).put("name",n).put("contact",c))}){o->dialog.dismiss();payment(o.optString("id"),o)}})}
    private fun payment(id:String,o:JSONObject){val body=column();body.setBackgroundColor(bg);val pay=o.optJSONObject("payment")?:JSONObject();add(body,text(o.optString("productName"),20f,blue));add(body,text(id,12f,muted));add(body,text(money(o.optLong("amount")),26f));add(body,text(duration(o.optString("plan"))));body.addView(ImageView(activity).apply {setImageResource(R.drawable.vip_qris_ryuza);adjustViewBounds=true;scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(Color.WHITE);layoutParams=LinearLayout.LayoutParams(-1,-2)});add(body,text(l("Penerima: RYUZA OFFICIAL. Periksa nama penerima sebelum membayar.","Recipient: RYUZA OFFICIAL. Check the recipient before paying."),13f,muted));add(body,text(l("Bayar nominal tepat lalu kirim bukti kepada admin. Tombol ini bukan verifikasi bank.","Pay the exact amount and send proof to the admin. This button does not verify bank payment.")));val dialog=popup("QRIS",body);add(body,button(l("Sudah bayar • WhatsApp","Paid • WhatsApp")){work({api("vipMarkPaid",JSONObject().put("id",id))}){dialog.dismiss();ordersMode=true;refresh();val number=pay.optString("whatsapp");if(number.matches(Regex("[1-9][0-9]{7,14}"))){val msg="VIP payment confirmation\nID: $id\nSkin: ${o.optString("productName")}\nDuration: ${duration(o.optString("plan"))}\nTotal: ${money(o.optLong("amount"))}\nCustomer: ${o.optString("name")}\nPlease attach payment proof.";whatsapp("https://wa.me/$number?text="+Uri.encode(msg))}}})}
    private fun renderOrders(data:JSONObject){list.removeAllViews();val all=entries(data).sortedByDescending{it.second.optLong("createdAt")};if(all.isEmpty())add(list,text(l("Belum ada pesanan","No orders yet"),14f,muted));all.forEach{(id,o)->val c=card();add(c,text(o.optString("productName"),20f,blue));add(c,text(id,11f,muted));add(c,text(duration(o.optString("plan"))+" · "+money(o.optLong("amount"))));val state=o.optString("status");val expiry=o.optLong("expiresAt",-1);val shown=when(state){"unpaid"->l("Belum bayar","Unpaid");"pending"->l("Menunggu konfirmasi admin","Awaiting admin confirmation");"active"->if(expiry==0L)l("Aktif • Selamanya","Active • Permanent")else l("Masa berlaku sampai ","Valid until ")+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(expiry));else->l("Dicabut","Revoked")};add(c,text(shown,14f,blue));if(state=="unpaid"||state=="pending")add(c,button(l("Pembayaran / bukti","Payment / proof")){payment(id,o)});if(state=="active"){val key=o.optString("serial");add(c,text(key,12f));add(c,button(l("Salin serial","Copy key")){(activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("VIP key",key))});add(c,button(l("Verifikasi & unduh","Verify & download")){redeem(o.optString("productId"),o.optString("productName"),key)})};add(list,c)}}
    private fun redeem(id:String,name:String,key:String=""){val body=column();body.setBackgroundColor(bg);val input=field("VIP serial key");input.setText(key);add(body,input);val dialog=popup(name,body);add(body,button(l("Verifikasi & pasang ZIP","Verify & install ZIP")){val serial=input.text.toString().trim();work({val result=api("vipVerify",JSONObject().put("productId",id).put("serial",serial));download(result.optString("download"),id,name)}){f->dialog.dismiss();install(f)}})}
    private fun download(link:String,id:String,name:String):File {require(link.startsWith("https://")){"HTTPS download required"};val dir=File(File(activity.cacheDir,"vip-zips"),java.util.UUID.randomUUID().toString()).apply{mkdirs()};val safe=name.replace(Regex("[^A-Za-z0-9._-]"),"_").take(70);val file=File(dir,"VIP_${id.take(40)}_${safe}.zip");val part=File(dir,file.name+".part");var con:HttpURLConnection?=null;try{val c=URL(link).openConnection() as HttpURLConnection;con=c;c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=30000;require(c.responseCode==200){"Download must be a direct HTTPS ZIP (no redirects)"};c.inputStream.use{src->part.outputStream().use{out->val buf=ByteArray(65536);var total=0L;while(true){val n=src.read(buf);if(n<0)break;total+=n;require(total<=512L*1024*1024){"ZIP exceeds 512 MB"};out.write(buf,0,n)}}};java.util.zip.ZipFile(part).use{require(it.size()>0){"Empty ZIP"}};require(part.renameTo(file)){"Cannot save ZIP"};return file}finally{con?.disconnect();part.delete();if(!file.exists())dir.delete()}}
}
