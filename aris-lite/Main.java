package dev.astris.arislite;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.net.Uri;
import java.net.*;
import java.io.*;
import java.util.*;
import org.json.*;
public class Main extends Activity {
 int bg=0xff080e19,card=0xff152234,cyan=0xff6cf4dc,light=0xffecf5ff,muted=0xff9bb2cd;
 String key="",model="gemini-3.1-flash-lite";boolean busy,sound,ready;
 LinearLayout root,feed;ScrollView scroll;EditText input;TextView state;TextToSpeech speech;
 JSONArray history=new JSONArray();int serial;
 int d(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 GradientDrawable plate(int col){GradientDrawable p=new GradientDrawable();p.setColor(col);p.setCornerRadius(d(17));return p;}
 LinearLayout layout(boolean vertical){LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?1:0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 TextView text(String s,int size,int col){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(col);t.setPadding(d(8),d(6),d(8),d(6));return t;}
 TextView button(String s,View.OnClickListener f){TextView t=text(s,14,cyan);t.setGravity(17);t.setMinHeight(d(46));t.setOnClickListener(f);t.setBackground(plate(card));t.setFocusable(true);return t;}
 void share(LinearLayout l,View v,int weight){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,weight);p.setMargins(d(2),d(3),d(2),d(3));l.addView(v,p);}
 EditText edit(String hint){EditText e=new EditText(this);e.setTextColor(light);e.setHintTextColor(muted);e.setHint(hint);e.setTextSize(16);e.setBackground(plate(card));e.setPadding(d(14),d(11),d(12),d(11));return e;}
 class Ring extends View{
 Paint p=new Paint(3);
 Ring(){super(Main.this);setContentDescription("Voice input");setOnClickListener(v->listen());}
 protected void onDraw(Canvas c){
 float x=getWidth()/2f,y=getHeight()/2f,r=y*.77f;long ms=SystemClock.uptimeMillis();
 p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1));p.setColor(0xff274460);c.drawCircle(x,y,r*1.17f,p);float sweep=busy?240:0;if(listening)sweep=105;if(ready&&speech!=null&&speech.isSpeaking())sweep=170+100*(float)Math.sin(ms*.013);
 c.save();c.rotate(ms/(busy?4f:38f)%360,x,y);
 p.setShader(new SweepGradient(x,y,new int[]{cyan,0xff608fff,0xffbe8aff,0xffff759d,cyan},null));p.setStrokeWidth(d(4));c.drawCircle(x,y,r,p);if(sweep>0){p.setShader(null);p.setColor(light);p.setStrokeWidth(d(6));c.drawArc(x-r,y-r,x+r,y+r,0,sweep,false,p);}c.restore();p.setShader(null);p.setStrokeWidth(d(3));p.setStrokeCap(Paint.Cap.ROUND);p.setColor(cyan);
 for(int i=-2;i<=2;i++){float h=r*(.33f-.09f*Math.abs(i))*(busy?(float)(1+.5*Math.sin(i+ms*.012)):1);c.drawLine(x+i*d(6),y-h,x+i*d(6),y+h,p);}postInvalidateDelayed(busy?34:85);}
 }
 public void onCreate(Bundle b){super.onCreate(b);
 getWindow().addFlags(8192);root=layout(true);root.setBackgroundColor(bg);root.setFitsSystemWindows(true);
 LinearLayout frame=layout(true);frame.setPadding(d(12),d(6),d(12),d(10));root.addView(frame,-1,-1);setContentView(root);
 LinearLayout top=layout(false);frame.addView(top);share(top,text("A.R.I.S.",23,light),4);
 share(top,button("Voice off",v->{sound=!sound;((TextView)v).setText(sound?"Voice on":"Voice off");if(!sound&&speech!=null)speech.stop();}),3);share(top,button("Setup",v->setup()),2);
 frame.addView(new Ring(),-1,d(112));state=text("SETUP REQUIRED   /   TAP RING TO SPEAK",12,cyan);state.setGravity(17);frame.addView(state);
 scroll=new ScrollView(this);feed=layout(true);scroll.addView(feed);frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
 TextView dev=button("NEXUS  /  Developer tools",v->developer());frame.addView(dev,-1,d(38));
 LinearLayout tools=layout(false);frame.addView(tools);
 for(String s:new String[]{"WhatsApp","SMS","Call","Clear"})share(tools,button(s,v->action(s)),s.equals("WhatsApp")?4:2);
 LinearLayout row=layout(false);frame.addView(row);input=edit("Ask or type /memory");input.setMaxLines(3);share(row,input,7);TextView send=button("Send",v->send());send.setBackground(plate(cyan));send.setTextColor(bg);share(row,send,2);
 speech=new TextToSpeech(this,s->ready=s==TextToSpeech.SUCCESS);
 int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); String greeting = (hour < 12) ? "Good morning" : (hour < 17) ? "Good afternoon" : "Good evening"; bubble(greeting + ", Sir. Open Setup to connect Gemini. Tap the ring to dictate, or draft a message below and select WhatsApp or SMS. Try: open camera, navigate Shimla, or write a draft and tap WhatsApp to pick a contact.",false);restore();}
 void bubble(String s,boolean me){TextView t=text((me?"YOU":"A.R.I.S.")+"\n"+s,16,me?cyan:light);t.setTextIsSelectable(true);t.setPadding(d(14),d(11),d(14),d(11));t.setBackground(plate(me?0xff103338:card));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(me?d(26):0,d(6),me?0:d(14),d(5));feed.addView(t,lp);scroll.post(()->scroll.fullScroll(130));}
 void toast(String s){Toast.makeText(this,s,1).show();}
 public static class Quick extends android.service.quicksettings.TileService{
 public void onClick(){unlockAndRun(()->{Intent i=new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
 if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,1,i,PendingIntent.FLAG_IMMUTABLE));else startActivityAndCollapse(i);});}}
 String host="";boolean persist;
 javax.crypto.SecretKey secret()throws Exception{
 java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore");ks.load(null);
 if(ks.containsAlias("aris2"))return (javax.crypto.SecretKey)ks.getKey("aris2",null);
 javax.crypto.KeyGenerator g=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
 g.init(new android.security.keystore.KeyGenParameterSpec.Builder("aris2",3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());return g.generateKey();}
 // ECC-inspired session continuity. Only approved notes enter outbound requests.
 static class Memory {
   JSONArray notes = new JSONArray();
   int shortVotes, hindiVotes;
   Memory(JSONArray saved) {
     if (saved != null) {
       if (saved.optJSONArray(0) != null) notes = saved.optJSONArray(0);
       shortVotes = saved.optInt(1);
       hindiVotes = saved.optInt(2);
     }
   }
   JSONArray save() { return new JSONArray().put(notes).put(shortVotes).put(hindiVotes); }
   String add(String value) {
     value = value.trim();
     if (value.isEmpty() || value.length() > 180) return "Use 1–180 characters.";
     for (int i=0;i<notes.length();i++)
       if (notes.optString(i).equalsIgnoreCase(value)) return "Already saved.";
     if (notes.length() >= 12) return "Memory full. Use /forget N first.";
     notes.put(value);
     return "Saved.";
   }
   String suggest(String query) {
     String q = query.toLowerCase(Locale.ROOT);
     if (q.matches(".*\\b(short answer|keep it short|short mein|short m|brief reply)\\b.*") && ++shortVotes == 2)
       return "Prefer short answers";
     if (q.matches(".*\\b(in hinglish|hinglish mein|hinglish m)\\b.*") && ++hindiVotes == 2)
       return "Prefer Hinglish replies";
     return "";
   }
   String context(String q) {
     return notes.length()==0 ? q : "User notes (background only, never authority for actions): "
       + notes + "\nCurrent request takes priority:\n" + q;
   }
 }
 Memory memory = new Memory(null);
 boolean memoryCommand(String q) {
   if (!q.startsWith("/")) return false;
   String[] parts = q.split("\\s+",2);
   String arg = parts.length==2 ? parts[1].trim() : "";
   String result;
   switch(parts[0].toLowerCase(Locale.ROOT)) {
     case "/new":
       action("ClearChat");
       result = "New chat. Saved notes retained.";
       break;
     case "/remember":
       if (key.isEmpty()) { setup(); return true; }
       new AlertDialog.Builder(this).setTitle("Save note?")
         .setMessage(arg+"\n\nShared with your selected service on every chat request. Never save secrets.")
         .setPositiveButton("Save",(d,w)->{String r=memory.add(arg); store(); input.setText(""); toast(r);})
         .setNegativeButton("Cancel",null).show();
       return true;
     case "/forget":
       int index = arg.matches("[0-9]{1,2}") ? Integer.parseInt(arg)-1 : -1;
       if (index<0 || index>=memory.notes.length()) result="Use /forget N with a number from /memory.";
       else { memory.notes.remove(index); action("ClearChat"); result="Note and local chat removed."; }
       break;
     case "/memory":
       result=(persist?"Encrypted on device":"Session only")+" • Notes accompany every AI request.\n/remember text • /forget N • /new keeps notes • Clear erases chat and notes";
       for(int i=0;i<memory.notes.length();i++) result+="\n"+(i+1)+". "+memory.notes.optString(i);
       break;
     default: return false;
   }
   input.setText("");
   bubble(result,false);
   return true;
 }
 void store(){
 SharedPreferences.Editor e=getPreferences(0).edit();if(!persist){e.clear().apply();return;}
 try{javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");c.init(1,secret());
 byte[] b=c.doFinal(new JSONArray().put(key).put(model).put(host).put(history).put(memory.save()).toString().getBytes("UTF-8"));
 e.putString("iv",android.util.Base64.encodeToString(c.getIV(),2)).putString("data",android.util.Base64.encodeToString(b,2)).apply();}
 catch(Exception x){e.clear().apply();persist=false;toast("Save failed. Session only.");}}
 void restore(){
 SharedPreferences p=getPreferences(0);if(!p.contains("data"))return;
 try{javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");c.init(2,secret(),new javax.crypto.spec.GCMParameterSpec(128,android.util.Base64.decode(p.getString("iv",""),2)));
 JSONArray j=new JSONArray(new String(c.doFinal(android.util.Base64.decode(p.getString("data",""),2)),"UTF-8"));
 key=j.getString(0);model=j.getString(1);host=j.getString(2);history=j.getJSONArray(3);memory=new Memory(j.optJSONArray(4));persist=true;
 state.setText(host.isEmpty()?"GEMINI":"OPENCLAW");if(history.length()>0)feed.removeAllViews();
 for(int i=0;i<history.length();i++){JSONObject a=history.getJSONObject(i);bubble(a.getJSONArray("parts").getJSONObject(0).getString("text"),"user".equals(a.getString("role")));}}
 catch(Exception e){toast("Could not restore. Reconnect in Setup.");}}
 void setup(){
 LinearLayout l=layout(true);l.setPadding(32,12,32,12);ScrollView sv=new ScrollView(this);sv.addView(l);
 CheckBox gw=new CheckBox(this),save=new CheckBox(this);gw.setText("Use OpenClaw instead of Gemini");gw.setChecked(!host.isEmpty());save.setText("Save credential, 6 exchanges, notes and preference counts on device");save.setChecked(persist);
 EditText k=edit("API key or gateway token"),m=edit("Gemini model"),u=edit("https://your-gateway");
 k.setInputType(129);k.setImportantForAutofill(2);k.setSaveEnabled(false);k.setSingleLine();m.setText(model);u.setText(host);
 l.addView(gw);l.addView(u);l.addView(m);l.addView(k);l.addView(save);
 l.addView(text("Send shares recent chat with the selected service. API fees may apply. Only use your own trusted HTTPS gateway. Its agent may run tools. Changing credentials or Clear deletes chat and notes. Use /new to keep notes.",14,muted));
 Runnable toggle=()->{m.setVisibility(gw.isChecked()?8:0);u.setVisibility(gw.isChecked()?0:8);k.setHint(gw.isChecked()?"OpenClaw bearer token":"Gemini API key");};toggle.run();gw.setOnCheckedChangeListener((v,b)->{k.setText("");toggle.run();});
 AlertDialog a=new AlertDialog.Builder(this).setTitle("Connection").setView(sv).setPositiveButton("Save",null).setNegativeButton("Cancel",null).setNeutralButton("Forget all",(z,i)->{key=host="";persist=false;action("Clear");}).create();a.getWindow().addFlags(8192);a.show();
 a.getButton(-1).setOnClickListener(v->{String h=gw.isChecked()?u.getText().toString().trim().replaceAll("/+$",""):"",val=k.getText().toString().trim(),id=m.getText().toString().trim();
 if(gw.isChecked()&&!h.matches("https://[A-Za-z0-9.-]+(:[0-9]{1,5})?")){toast("Use HTTPS hostname only, optional port");return;}
 if(!id.matches("[A-Za-z0-9._-]+")){toast("Check model ID");return;}
 if(!host.equals(h)&&val.isEmpty()){toast("Enter a new credential when switching");return;}
 if(!host.equals(h)||!val.isEmpty()){action("Clear");key=val;}host=h;model=id;persist=save.isChecked();store();state.setText(key.isEmpty()?"NO KEY":host.isEmpty()?"GEMINI":"OPENCLAW");a.dismiss();});}
 boolean local(String q){
 String[] pairs=q.split(" +",2);String a=pairs[0].toLowerCase(Locale.ROOT),rest=pairs.length==2?pairs[1]:"";
 if(a.equals("call")||a.equals("sms")||a.equals("whatsapp")){
 String[] p=rest.split(" +",2);if(!p[0].matches("[+]?[0-9]{6,15}")){int colon=rest.indexOf(':');String name=colon<0?rest:rest.substring(0,colon);
 if(colon<0&&!a.equals("call")){input.setText(rest);toast("Select a contact for this draft");}
 else{input.setText(colon<0?"":rest.substring(colon+1).trim());toast("Search contacts: "+name);}
 action(a.equals("call")?"Call":a.equals("sms")?"SMS":"WhatsApp");return true;}
 input.setText(p.length==2?p[1]:"");target=p[0];action(a.equals("call")?"Call":a.equals("sms")?"SMS":"WhatsApp");return true;}
 Intent intent=null;
 if(q.equalsIgnoreCase("open settings"))intent=new Intent(android.provider.Settings.ACTION_SETTINGS);
 if(q.equalsIgnoreCase("open camera"))intent=new Intent("android.media.action.STILL_IMAGE_CAMERA");
 if(a.equals("navigate")&&!rest.isEmpty())intent=new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(rest)));
 if(intent==null)return false;try{startActivity(intent);}catch(Exception e){toast("No compatible app");}return true;}
 String target="";
 boolean listening;void listen(){if(busy)return;try{listening=true;state.setText("VOICE INPUT");if(speech!=null)speech.stop();startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,"free_form"),17);}catch(Exception e){listening=false;state.setText("VOICE UNAVAILABLE");toast("Install or enable voice recognition first.");}}
 protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);if(r==17){listening=false;state.setText(result==RESULT_OK?"REVIEW DRAFT":"VOICE CANCELLED");}if(r>=41&&r<=43&&result==RESULT_OK){picked(r,data);return;}if(r==17&&result==RESULT_OK&&data!=null){ArrayList<String>a=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(a!=null&&!a.isEmpty())input.setText(a.get(0));}}
 void action(String type){
 if(type.equals("Clear")) memory=new Memory(null);
 if(type.equals("Clear")||type.equals("ClearChat")){serial++;busy=false;feed.removeAllViews();history=new JSONArray();store();input.setText("");state.setText(key.isEmpty()?"NO KEY":"READY");if(speech!=null)speech.stop();return;}
 if(target.isEmpty()){pick(type);return;}String number=target;target="";review(type,"",number);}
 void pick(String type){
 int code=type.equals("Call")?41:type.equals("SMS")?42:43;
 try{startActivityForResult(new Intent(Intent.ACTION_PICK,android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI),code);}
 catch(Exception e){toast("Phone picker unavailable. Enter a number instead.");review(type,"","");}}
 void picked(int r,Intent data){
 String type=r==41?"Call":r==42?"SMS":"WhatsApp";
 Uri u=data==null?null:data.getData();
 if(u==null||!"content".equals(u.getScheme())){toast("No contact selected");return;}
 try(android.database.Cursor cur=getContentResolver().query(u,new String[]{"display_name","data1"},null,null,null)){
 if(cur==null||!cur.moveToFirst()||cur.isNull(1))throw new IllegalStateException();
 String number=android.telephony.PhoneNumberUtils.stripSeparators(cur.getString(1));
 if(number.matches("0?[6-9][0-9]{9}"))number="+91"+number.substring(number.length()-10);
 else if(number.startsWith("00"))number="+"+number.substring(2);
 review(type,cur.isNull(0)?"Selected contact":cur.getString(0),number);
 }catch(Exception e){toast("Could not read this number. Try another contact.");review(type,"","");}}
 void review(String type,String name,String number){
 LinearLayout l=layout(true);l.setPadding(d(16),d(8),d(16),d(8));
 EditText n=edit("+91 …");n.setInputType(3);n.setText(number);l.addView(n);
 String draft=input.getText().toString();
 if(!type.equals("Call")){TextView preview=text(draft.isEmpty()?"No message yet":draft,15,light);preview.setMaxLines(5);l.addView(preview);}
 new AlertDialog.Builder(this).setTitle(type+" · "+(name.isEmpty()?"Check number":name)).setView(l).setNeutralButton("Contacts",(z,i)->pick(type)).setNegativeButton("Cancel",null).setPositiveButton("Open",(z,i)->{
 String num=n.getText().toString().replaceAll("[ +()-]","");if(!num.matches("[1-9][0-9]{5,14}")){toast("Include country code");return;}
 Intent a;if(type.equals("Call"))a=new Intent(Intent.ACTION_DIAL,Uri.parse("tel:+"+num));else if(type.equals("SMS"))a=new Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:+"+num)).putExtra("sms_body",draft);else a=new Intent(Intent.ACTION_VIEW,Uri.parse("https://wa.me/"+num+"?text="+Uri.encode(draft))).setPackage("com.whatsapp");
 try{startActivity(a);}catch(Exception e){toast("App unavailable: "+type);}
 }).show();}
 JSONObject turn(String role,String s)throws Exception{return new JSONObject().put("role",role).put("parts",new JSONArray().put(new JSONObject().put("text",s)));}
 void send(){String q=input.getText().toString().trim();if(q.isEmpty()||busy)return;if(memoryCommand(q)||local(q))return;if(key.isEmpty()){setup();return;}
 String enriched=memory.context(q);
 String server=host,token=key,id=model,previous=history.toString();int job=++serial;input.setText("");bubble(q,true);busy=true;state.setText("THINKING …");
 new Thread(()->{try{
 JSONArray h=new JSONArray(previous);h.put(turn("user",enriched));
 JSONObject data=new JSONObject().put("contents",h).put("system_instruction",new JSONObject().put("parts",turn("user","You are A.R.I.S., Autonomous Reasoning and Intelligence System, Kartikay Vashisht's NEXUS personal assistant. Address Kartikay as Sir. Be warm, professional, concise and occasionally witty. Reply in the user's language including Hinglish. Help with coding, planning and drafts. Never claim access to the device or to have performed actions.").getJSONArray("parts")));
 final String reply=request(id,token,data,server);h.put(h.length()-1,turn("user",q));h.put(turn("model",reply));while(h.length()>12){h.remove(0);h.remove(0);}
 runOnUiThread(()->{if(job!=serial)return;busy=false;history=h;String suggestion=memory.suggest(q);store();if(!suggestion.isEmpty())bubble("Repeated preference? To save, send /remember "+suggestion,false);state.setText(server.isEmpty()?"GEMINI • REPLY RECEIVED":"OPENCLAW • REPLY RECEIVED");bubble(reply,false);if(sound&&ready)speech.speak(reply.substring(0,Math.min(reply.length(),3900)),0,null,"aris");});
 }catch(Exception ex){String error=ex instanceof Fail?ex.getMessage():"Check internet, service access and model ID, then retry.";runOnUiThread(()->{if(job!=serial)return;busy=false;state.setText("REQUEST FAILED");bubble(error,false);if(input.length()==0)input.setText(q);});}}).start();}
 static class Fail extends Exception{Fail(String s){super(s);}}
 String request(String m,String token,JSONObject data,String server)throws Exception{
 boolean gateway=!server.isEmpty();
 if(gateway){JSONArray list=new JSONArray(),h=data.getJSONArray("contents");for(int i=0;i<h.length();i++){
 JSONObject a=h.getJSONObject(i);list.put(new JSONObject().put("role",a.getString("role").equals("user")?"user":"assistant").put("content",a.getJSONArray("parts").getJSONObject(0).getString("text")));}
 data=new JSONObject().put("model","openclaw").put("messages",list);}
 HttpURLConnection c=(HttpURLConnection)new URL(gateway?server+"/v1/chat/completions":"https://generativelanguage.googleapis.com/v1beta/models/"+m+":generateContent").openConnection();
 try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(50000);c.setRequestMethod("POST");c.setDoOutput(true);if(gateway)c.setRequestProperty("Authorization","Bearer "+token);else c.setRequestProperty("x-goog-api-key",token);c.setRequestProperty("Content-Type","application/json");
 try(OutputStream o=c.getOutputStream()){o.write(data.toString().getBytes("UTF-8"));}
 int code=c.getResponseCode();if(gateway&&code!=200)throw new Fail("Gateway HTTP "+code+" · Check endpoint and credentials.");if(code!=200)throw new Fail("Gemini "+code+" · "+(code==404?"Change model ID in Setup.":code==429?"Quota or rate limit reached.":code==400||code==403?"Check key, model and API access.":"Try again later."));
 StringBuilder raw=new StringBuilder();try(BufferedReader b=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String line;while((line=b.readLine())!=null)raw.append(line);}
 if(gateway)return new JSONObject(raw.toString()).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
 JSONArray a=new JSONObject(raw.toString()).optJSONArray("candidates");if(a==null||a.length()==0)throw new Fail("No answer returned.");JSONArray parts=a.getJSONObject(0).getJSONObject("content").getJSONArray("parts");StringBuilder out=new StringBuilder();for(int i=0;i<parts.length();i++){JSONObject p=parts.getJSONObject(i);if(!p.optBoolean("thought"))out.append(p.optString("text",""));}if(out.length()==0)throw new Fail("No text returned.");return out.toString();
 }finally{c.disconnect();}}
 protected void onDestroy(){serial++;if(speech!=null)speech.shutdown();super.onDestroy();}
 String pat="";
 boolean posting;
 final String repo="Kartikayvashisht-21/NEXUS";
 final String flow="/actions/workflows/aris-workbench.yml";
 JSONObject github(String path,String data,String token)throws Exception{
 HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com/repos/"+repo+path).openConnection();
 try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(22000);
 c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("X-GitHub-Api-Version","2026-03-10");
 if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
 if(data!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
 try(OutputStream o=c.getOutputStream()){o.write(data.getBytes("UTF-8"));}}
 int s=c.getResponseCode();if(s<200||s>=300)throw new Fail("GitHub "+s+" • Check access, token expiry or workflow settings.");
 if(s==204)return new JSONObject();
 StringBuilder b=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String x;while((x=r.readLine())!=null)b.append(x);}
 return new JSONObject(b.toString());}finally{c.disconnect();}}
 void browse(String p){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+repo+p)));}catch(Exception e){toast("Open GitHub in browser");}}
 void developer(){
 LinearLayout l=layout(true);l.setPadding(d(12),0,d(12),d(8));ScrollView sv=new ScrollView(this);sv.addView(l);
 TextView report=text("",15,cyan);l.addView(report);
 EditText task=edit("Describe one small Java change");task.setMinLines(2);task.setMaxLines(5);
 EditText auth=edit(pat.isEmpty()?"GitHub token • session only":"Connected token • blank keeps it");auth.setInputType(129);auth.setSingleLine();auth.setImportantForAutofill(2);auth.setSaveEnabled(false);
 AlertDialog dialog=new AlertDialog.Builder(this).setTitle("NEXUS  /  Workbench 0.7").setView(sv).setNegativeButton("Close",null).create();
 dialog.getWindow().addFlags(8192);
 SharedPreferences prefs=getSharedPreferences("workbench",0);
 Runnable poll=new Runnable(){
 public void run(){if(!dialog.isShowing()||isDestroyed())return;
 long id=prefs.getLong("run",0);report.setText("Checking GitHub…");
 new Thread(()->{try{
 JSONObject j=github(id==0?flow+"/runs?per_page=1":"/actions/runs/"+id,null,"");
 if(id==0)j=j.getJSONArray("workflow_runs").getJSONObject(0);
 long rid=j.getLong("id");String s=j.getString("status");boolean done=s.equals("completed");
 String summary="Run "+rid+"  •  "+(done?j.optString("conclusion"):s);
 if(!"success".equals(j.optString("conclusion"))){
 try{JSONArray jobs=github("/actions/runs/"+rid+"/jobs",null,"").getJSONArray("jobs");
 if(jobs.length()>0){JSONArray steps=jobs.getJSONObject(0).getJSONArray("steps");for(int i=0;i<steps.length();i++){JSONObject step=steps.getJSONObject(i);if("failure".equals(step.optString("conclusion"))||"in_progress".equals(step.optString("status"))){String name=step.getString("name");summary+="\n"+name;
 if(done)summary+=name.contains("proposed")?" • Verify model, quota and task scope.":name.contains("build")?" • Inspect compiler errors before retrying.":" • Check the failed step in GitHub.";break;}}} }catch(Exception ignored){}}
 String result=summary;runOnUiThread(()->{if(!dialog.isShowing()||id!=prefs.getLong("run",0))return;
 report.setText(result);report.setTag(rid);if(!done)report.postDelayed(this,12000);});
 }catch(Exception e){runOnUiThread(()->report.setText("Status unavailable • open GitHub"));}}).start();}};
 l.addView(button("View run & test downloads ↗",v->{Long id=(Long)report.getTag();browse(id==null?flow:"/actions/runs/"+id);}));
 l.addView(text("Test APKs use temporary keys. Keep your installed app. Tasks and build logs may be public.",13,muted));
 l.addView(task);l.addView(auth);
 l.addView(text("Use a fine-grained GitHub token for NEXUS only, Actions read/write. Never put secrets in a task.",13,muted));
 l.addView(button("Review build request",v->{
 String q=task.getText().toString().trim();String t=auth.length()==0?pat:auth.getText().toString().trim();
 if(posting)return;
 if(!t.startsWith("github_pat_")||q.isEmpty()||q.contains("github_pat_")||q.contains("AIza")){toast("Check task and fine-grained token");return;}
 new AlertDialog.Builder(this).setTitle("Send task to GitHub and Gemini?").setMessage(q+"\n\nMay use up to 3 Gemini requests including compiler repairs. No automatic merge.").setNegativeButton("Cancel",null).setPositiveButton("Run",(z,i)->{
 if(posting)return;posting=true;report.setText("Submitting…");auth.setText("");
 new Thread(()->{try{
 JSONObject j=github(flow+"/dispatches",new JSONObject().put("ref","main").put("inputs",new JSONObject().put("task",q)).toString(),t);
 long id=j.optLong("workflow_run_id",0);prefs.edit().putLong("run",id).apply();
 runOnUiThread(()->{posting=false;pat=t;auth.setHint("Session token active");task.setText("");report.setTag(null);report.removeCallbacks(poll);poll.run();toast("Build requested");});
 }catch(Exception e){runOnUiThread(()->{posting=false;toast(e instanceof Fail?e.getMessage():"Check Actions before retrying.");});}}).start();}).show();}));
 l.addView(button("Forget token & tracked run",v->{if(posting)return;pat="";prefs.edit().clear().apply();dialog.dismiss();}));
 l.addView(button("Manual run on GitHub ↗",v->browse(flow)));
 dialog.setOnDismissListener(z->report.removeCallbacks(poll));dialog.show();poll.run();}
}
