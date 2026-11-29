package com.veil.anonymous;
import android.app.Activity;
import android.content.Intent;
import android.util.Base64;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import org.json.JSONObject;
import java.io.OutputStream;
import android.os.Bundle;
import android.os.Build;
import android.webkit.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.graphics.Color;
import android.graphics.Typeface;
public class MainActivity extends Activity {
 private static final String HOST="veil-anonymous-chat-lemon.vercel.app";
 private static final String HOME="https://"+HOST+"/";
 private WebView web;
 private String pendingInvite;
 private boolean openChatsPending=false, entryAccepted=false;
 private void consumeNotificationIntent(Intent intent){if(intent!=null&&FriendNotificationJob.OPEN_CHATS.equals(intent.getAction())){openChatsPending=true;intent.setAction(null);}}
 private void openNotificationChats(){if(!entryAccepted||!openChatsPending||web==null||!trusted(web.getUrl()))return;web.evaluateJavascript("Boolean(window.__veilOpenNotificationChats&&window.__veilOpenNotificationChats())",result->{if("true".equals(result))openChatsPending=false;});}
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);consumeNotificationIntent(intent);openNotificationChats();}

 private androidx.webkit.JavaScriptReplyProxy contactReply;
 private String contactRequest, selectedContactId, selectedContactNumber;
 private long selectedContactUntil;
 private String friendsScript(){try(java.io.InputStream in=getAssets().open("veil-friends.js");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toString("UTF-8");}catch(Exception e){return "";}}
 private static final String NOTIFICATION_CHOICE="notification_onboarding_choice";
 // Policy version is intentionally independent of app version. Increment on material policy changes.
 private static final int POLICY_VERSION=1;
 private android.content.SharedPreferences onboardingPrefs(){return getSharedPreferences("veil_onboarding",MODE_PRIVATE);}
 private boolean acceptedPolicy(){return onboardingPrefs().getInt("accepted_policy",0)==POLICY_VERSION;}
 private void showPolicies(){String[] names={"Privacy notice (draft)","Beta terms (draft)","Community rules (draft)"};String[] files={"PRIVACY.md","TERMS.md","COMMUNITY_RULES.md"};new android.app.AlertDialog.Builder(this).setTitle("VEIL privacy & terms").setItems(names,(d,i)->readPolicy(files[i],names[i])).setNegativeButton("Close",null).show();}

 private android.content.SharedPreferences notificationPrefs(){return getSharedPreferences(FriendNotificationJob.PREFS,MODE_PRIVATE);}
 private void loadMessenger(){entryAccepted=true;showSplash();FriendNotificationJob.schedule(this);FriendPushService.sync(this);web.loadUrl(HOME);}
 private void notifyFirstLaunch(){
  android.content.SharedPreferences prefs=notificationPrefs();
  if(prefs.getBoolean("enabled",false)||prefs.getInt(NOTIFICATION_CHOICE,0)!=0){loadMessenger();return;}
  new android.app.AlertDialog.Builder(this).setTitle("Enable VEIL notifications?").setMessage("Get an alert when a friend sends you a message, even when VEIL is in the background. Google Firebase receives a device registration token, not your message text. You can change this anytime in VEIL settings.")
   .setPositiveButton("Enable",(d,w)->{prefs.edit().putInt(NOTIFICATION_CHOICE,1).apply();loadMessenger();if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},205);else if(!FriendNotificationJob.allowed(this))Toast.makeText(this,"You can allow notifications in Android Settings.",Toast.LENGTH_LONG).show();})
   .setNegativeButton("Not now",(d,w)->{prefs.edit().putInt(NOTIFICATION_CHOICE,2).apply();loadMessenger();}).setCancelable(false).show();
 }
 private void notificationReady(androidx.webkit.JavaScriptReplyProxy reply){
  if(!notificationPrefs().getBoolean("enabled",false)&&notificationPrefs().getInt(NOTIFICATION_CHOICE,0)!=1)return;
  if(!FriendNotificationJob.allowed(this))return;
  try{reply.postMessage(new JSONObject().put("action","notification_setup").put("enabled",true).toString());}catch(Exception ignored){}
 }
 private void bindStartupNotifications(String token){
  if(!token.matches("[a-f0-9]{64}")||!FriendNotificationJob.allowed(this)||(!notificationPrefs().getBoolean("enabled",false)&&notificationPrefs().getInt(NOTIFICATION_CHOICE,0)!=1))return;
  android.content.SharedPreferences p=notificationPrefs();
  if(!token.equals(p.getString("token",""))||!p.getBoolean("enabled",false)){p.edit().putString("token",token).putBoolean("enabled",true).putBoolean("push_opt_in",true).putInt(NOTIFICATION_CHOICE,1).apply();FriendNotificationJob.schedule(this);FriendPushService.sync(this);}
 }
 private void showNotificationSettings(){
  android.content.SharedPreferences p=notificationPrefs();
  boolean permitted=FriendNotificationJob.allowed(this),enabled=p.getBoolean("enabled",false),registered=p.getBoolean("push_registered",false),delivery=p.getBoolean("push_delivery",false);
  String state=!permitted?"Android notification permission: blocked":!enabled?"VEIL message notifications: off":registered&&delivery?"Firebase push: registered (delivery enabled)":registered?"Firebase push: registered (server delivery pending)":"Firebase push: registration pending; periodic checks available.";
  new android.app.AlertDialog.Builder(this).setTitle("Notifications").setMessage(state+"\n\nThe local test checks Android notifications only, not remote message delivery.").setNegativeButton("Close",null).setNeutralButton("Android settings",(d,w)->{Intent i=new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());startActivity(i);}).setPositiveButton("Test notification",(d,w)->FriendNotificationJob.testNotification(this)).show();
  if(enabled&&permitted&&(!registered||!delivery))FriendPushService.sync(this);
 }
 private void enableFriendNotifications(String token){
  getSharedPreferences(FriendNotificationJob.PREFS,MODE_PRIVATE).edit().putString("token",token).putBoolean("enabled",true).putBoolean("push_opt_in",true).putInt(NOTIFICATION_CHOICE,1).apply();
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},205);
  else{FriendNotificationJob.schedule(this);FriendPushService.sync(this);if(!FriendNotificationJob.allowed(this))Toast.makeText(this,"Enable VEIL notifications in Android Settings.",Toast.LENGTH_LONG).show();}
 }
 private void inviteContact(String code){if(pendingInvite!=null)return;pendingInvite=code;
  Intent picker=new Intent(Intent.ACTION_PICK,android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
  try{startActivityForResult(picker,206);}catch(Exception e){pendingInvite=null;shareInvite(code,null);}
 }
 private void contactResult(String request,androidx.webkit.JavaScriptReplyProxy reply,String name,boolean selected){
  if(reply==null||web==null||!trusted(web.getUrl())||isFinishing())return;
  try{reply.postMessage(new JSONObject().put("action","contact_result").put("request",request).put("selected",selected).put("name",name==null?"":name).toString());}catch(Exception ignored){}
 }
 private void pickContact(String request,androidx.webkit.JavaScriptReplyProxy reply){
  if(contactReply!=null||request==null||!request.matches("[a-f0-9]{32}"))return;
  selectedContactId=selectedContactNumber=null;selectedContactUntil=0;contactRequest=request;contactReply=reply;
  Intent i=new Intent(Intent.ACTION_PICK,android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
  try{startActivityForResult(i,207);}catch(Exception e){contactReply=null;contactRequest=null;contactResult(request,reply,"",false);}
 }
 private void inviteSelected(String code,String id){
  if(!validInvite(code))return;
  if(id!=null&&id.equals(selectedContactId)&&selectedContactNumber!=null&&android.os.SystemClock.elapsedRealtime()<selectedContactUntil){
   String number=selectedContactNumber;selectedContactId=selectedContactNumber=null;selectedContactUntil=0;shareInvite(code,number);
  }else inviteContact(code);
 }
 private static boolean validInvite(String code){return code!=null&&code.matches("(?:[0-9]{24}|[a-f0-9]{64})");}
 private static String formatInvite(String code){return code.matches("[0-9]{24}")?code.replaceAll("(.{4})(?!$)","$1 "):code;}
 private void copyInvite(String code){
  if(!validInvite(code))return;
  android.content.ClipData clip=android.content.ClipData.newPlainText("Private VEIL invitation",formatInvite(code));
  if(Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true);clip.getDescription().setExtras(extras);}
  android.content.ClipboardManager manager=getSystemService(android.content.ClipboardManager.class);if(manager!=null)manager.setPrimaryClip(clip);
  if(Build.VERSION.SDK_INT<33)Toast.makeText(this,"Private invitation copied",Toast.LENGTH_SHORT).show();
 }
 private void pasteInvite(androidx.webkit.JavaScriptReplyProxy reply){
  String code="";
  try{
   android.content.ClipboardManager manager=getSystemService(android.content.ClipboardManager.class);
   android.content.ClipData clip=manager==null?null:manager.getPrimaryClip();
   if(clip!=null&&clip.getItemCount()>0){
    CharSequence text=clip.getItemAt(0).getText();
    if(text!=null&&text.length()<=1000){
     String raw=text.toString().trim();
     String candidate=raw.replaceAll("[\\s-]","").toLowerCase(java.util.Locale.ROOT);
     if(validInvite(candidate))code=candidate;
     else{
      java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?im)^\\s*(?:private invitation )?(?:PIN|code):[ \\t]*([^\\r\\n]+)$").matcher(raw);
      if(m.find()){candidate=m.group(1).trim().replaceAll("[\\s-]","").toLowerCase(java.util.Locale.ROOT);if(validInvite(candidate))code=candidate;}
     }
    }
   }
  }catch(Exception ignored){}
  try{reply.postMessage(new JSONObject().put("action","invitation_pasted").put("code",code).toString());}catch(Exception ignored){}
 }
 private void shareInvite(String code,String number){
  if(!validInvite(code))return;
  String body="Join me on VEIL!\nPIN: "+formatInvite(code)+"\nCopy this message, open VEIL and tap Join with PIN > Paste & join. Keep it private.";
  try{Intent i;if(number!=null){i=new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",number,null));i.putExtra("sms_body",body);startActivity(i);}else{i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,body);startActivity(Intent.createChooser(i,"Invite a friend"));}}
  catch(Exception e){Toast.makeText(this,"Invitation sharing unavailable. Copy the code instead.",Toast.LENGTH_LONG).show();}
 }
 private VoiceController voice;
 private String communityScript(){try(java.io.InputStream in=getAssets().open("veil-community.js");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toString("UTF-8");}catch(Exception e){return "";}}
 private PermissionRequest pendingMic;
 private android.app.AlertDialog micDialog;
 private boolean callSupported;
 private String callScript(){try(java.io.InputStream in=getAssets().open("veil-call.js");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toString("UTF-8");}catch(Exception e){return "";}}
 private void denyMic(){if(micDialog!=null){micDialog.dismiss();micDialog=null;}if(pendingMic!=null){pendingMic.deny();pendingMic=null;}}
 private String[] requestedMediaPermissions(PermissionRequest req){
  java.util.ArrayList<String> permissions=new java.util.ArrayList<>();
  for(String resource:req.getResources()){
   if(PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource))permissions.add(android.Manifest.permission.RECORD_AUDIO);
   else if(PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource))permissions.add(android.Manifest.permission.CAMERA);
   else return null;
  }
  return permissions.isEmpty()?null:permissions.toArray(new String[0]);
 }
 private void grantMic(){PermissionRequest r=pendingMic;pendingMic=null;if(r==null)return;String[] permissions=requestedMediaPermissions(r);if(permissions==null||!trusted(web.getUrl())||!trusted(r.getOrigin().toString())){r.deny();return;}for(String permission:permissions){if(checkSelfPermission(permission)!=android.content.pm.PackageManager.PERMISSION_GRANTED){r.deny();return;}}r.grant(r.getResources());}
 private void requestMediaAccess(){if(pendingMic==null)return;String[] permissions=requestedMediaPermissions(pendingMic);if(permissions==null){denyMic();return;}java.util.ArrayList<String> missing=new java.util.ArrayList<>();for(String permission:permissions)if(checkSelfPermission(permission)!=android.content.pm.PackageManager.PERMISSION_GRANTED)missing.add(permission);if(missing.isEmpty())grantMic();else requestPermissions(missing.toArray(new String[0]),204);}
 private String voiceScript(){try(java.io.InputStream in=getAssets().open("veil-voice.js");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toString("UTF-8");}catch(Exception e){return "";}}
 private LinearLayout overlay;
 private FrameLayout root;
 private boolean failed=false;
 private boolean attachmentSupport=false;
 private ValueCallback<Uri[]> picker;
 private byte[] pendingSave;
 private static final int PICK=101,SAVE=102;
 private boolean trusted(String url){try{Uri u=Uri.parse(url);return "https".equals(u.getScheme())&&HOST.equals(u.getHost())&&(u.getPort()==-1||u.getPort()==443);}catch(Exception e){return false;}}

 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private TextView label(String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);return t;}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);consumeNotificationIntent(getIntent());
  root=new FrameLayout(this);root.setBackgroundColor(0xff101018);
  if(Build.VERSION.SDK_INT>=35){root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});}
  web=new WebView(this);web.setBackgroundColor(0xff101018);root.addView(web,new FrameLayout.LayoutParams(-1,-1));
  web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.getSettings().setUseWideViewPort(true);web.getSettings().setLoadWithOverviewMode(false);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  callSupported=true;web.getSettings().setMediaPlaybackRequiresUserGesture(false);
  attachmentSupport=WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER);
  if(attachmentSupport){
   WebViewCompat.addWebMessageListener(web,"VeilFriends",java.util.Collections.singleton("https://"+HOST),(view,message,origin,mainFrame,reply)->{
    if(!mainFrame||!trusted(origin.toString())||!trusted(view.getUrl()))return;
    runOnUiThread(()->{try{String raw=message.getData();if(raw==null||raw.length()>1000||isFinishing())return;JSONObject o=new JSONObject(raw);String action=o.optString("action");
     if("enable".equals(action)){String token=o.optString("token");if(token.matches("[a-f0-9]{64}"))new android.app.AlertDialog.Builder(this).setTitle("Enable friend notifications?").setMessage("Allow VEIL to register a Firebase Cloud Messaging device token with Google and the VEIL server. Generic notifications contain no message text. Until server delivery is enabled, VEIL checks unread messages periodically. Android may delay delivery.").setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,w)->enableFriendNotifications(token)).show();}
     else if("policies".equals(action)){if(entryAccepted)showPolicies();}
     else if("notification_ready".equals(action)){notificationReady(reply);}
     else if("notification_bind".equals(action)){bindStartupNotifications(o.optString("token"));}
     else if("disable".equals(action)){FriendPushService.disable(this,getSharedPreferences(FriendNotificationJob.PREFS,MODE_PRIVATE).getString("token",""));getSharedPreferences(FriendNotificationJob.PREFS,MODE_PRIVATE).edit().putBoolean("enabled",false).putInt(NOTIFICATION_CHOICE,2).remove("token").remove("last_notified").apply();getSystemService(android.app.job.JobScheduler.class).cancel(FriendNotificationJob.JOB_ID);getSystemService(android.app.NotificationManager.class).cancel(7042);Toast.makeText(this,"Friend notifications disabled",Toast.LENGTH_SHORT).show();}
     else if("settings".equals(action)){showNotificationSettings();}
     else if("unread".equals(action)){FriendNotificationJob.notifyLatest(this,o.optString("latest"));}
     else if("invite".equals(action)){String code=o.optString("code");if(validInvite(code))inviteContact(code);}
     else if("copy_invite".equals(action)){copyInvite(o.optString("code"));}
     else if("share_invite".equals(action)){shareInvite(o.optString("code"),null);}
     else if("paste_invite".equals(action)){pasteInvite(reply);}
     else if("pick_contact".equals(action)){pickContact(o.optString("request"),reply);}
     else if("invite_selected".equals(action)){inviteSelected(o.optString("code"),o.optString("request"));}
    }catch(Exception e){Toast.makeText(this,"Friend action unavailable",Toast.LENGTH_SHORT).show();}});
   });
   voice=new VoiceController(this);voice.attach(web);
   WebViewCompat.addWebMessageListener(web,"VeilFileSave",java.util.Collections.singleton("https://"+HOST),(view,message,origin,mainFrame,reply)->{
    if(!mainFrame||!trusted(origin.toString())||!trusted(view.getUrl())||pendingSave!=null)return;
    try{
     String raw=message.getData();if(raw==null||raw.length()>2700000)return;
     JSONObject obj=new JSONObject(raw);String name=obj.getString("name"),data=obj.getString("data");
     if(!name.matches("VEIL-attachment[.](jpg|png|webp|pdf|txt|mp4)")||data.length()>2600000)return;
     byte[] bytes=Base64.decode(data,Base64.DEFAULT);if(bytes.length>1900000)return;
     new android.app.AlertDialog.Builder(this).setTitle("Save attachment?").setMessage("Choose where to save "+name+". Only open files you trust.").setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
      if(pendingSave!=null)return;pendingSave=bytes;
      Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/octet-stream");i.putExtra(Intent.EXTRA_TITLE,name);
      try{startActivityForResult(i,SAVE);}catch(Exception e){pendingSave=null;Toast.makeText(this,"File saving unavailable",Toast.LENGTH_SHORT).show();}
     }).show();
    }catch(Exception e){Toast.makeText(this,"Attachment rejected",Toast.LENGTH_SHORT).show();}
   });
   web.getSettings().setUserAgentString(web.getSettings().getUserAgentString().replace("; wv)","; VEIL/4.9-rc2)"));
  }
  web.setWebChromeClient(new WebChromeClient(){
   @Override public void onPermissionRequest(PermissionRequest req){runOnUiThread(()->{
    if(!callSupported||!trusted(req.getOrigin().toString())||!trusted(web.getUrl())||pendingMic!=null||requestedMediaPermissions(req)==null){req.deny();return;}
    pendingMic=req;boolean video=java.util.Arrays.asList(req.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE);micDialog=new android.app.AlertDialog.Builder(MainActivity.this).setTitle(video?"Allow camera access for this video call?":"Allow microphone for this audio call?").setMessage("Allow only if you intentionally started or accepted this call. Camera or microphone content may be sent live to the other participant.").setNegativeButton("Deny",(d,w)->denyMic()).setPositiveButton("Allow",(d,w)->{micDialog=null;requestMediaAccess();}).setOnCancelListener(d->denyMic()).create();micDialog.show();
   });}
   @Override public void onPermissionRequestCanceled(PermissionRequest req){runOnUiThread(()->{if(pendingMic==req){pendingMic=null;if(micDialog!=null){micDialog.dismiss();micDialog=null;}}});}

   @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams params){
    if(!attachmentSupport||!trusted(v.getUrl()))return false;
    if(picker!=null)picker.onReceiveValue(null);picker=cb;
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
    i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png","image/webp","application/pdf","text/plain","video/mp4"});
    try{startActivityForResult(i,PICK);}catch(Exception e){picker=null;cb.onReceiveValue(null);}return true;
   }
  });
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();return !"https".equals(u.getScheme())||!HOST.equals(u.getHost());}
   @Override public void onPageFinished(WebView v,String url){if(attachmentSupport&&trusted(url)){v.evaluateJavascript("(function(){if(window.__veilSavePatched)return;window.__veilSavePatched=true;const blobs=new Map(),create=URL.createObjectURL.bind(URL),revoke=URL.revokeObjectURL.bind(URL);URL.createObjectURL=function(b){const u=create(b);if(b instanceof Blob&&b.size<=1900000&&blobs.size<8)blobs.set(u,b);return u;};URL.revokeObjectURL=function(u){blobs.delete(u);return revoke(u);};const old=HTMLAnchorElement.prototype.click;HTMLAnchorElement.prototype.click=function(){if(this.href.startsWith('blob:')&&/^VEIL-attachment[.](jpg|png|webp|pdf|txt|mp4)$/.test(this.download)){const name=this.download;Promise.resolve(blobs.get(this.href)).then(b=>{if(!b||b.size>1900000)throw Error('File unavailable');const reader=new FileReader();reader.onload=()=>VeilFileSave.postMessage(JSON.stringify({name,data:reader.result.split(',')[1]}));reader.readAsDataURL(b)}).catch(()=>alert('Unable to save attachment'));return;}return old.call(this);};})()",null);}if(voice!=null&&trusted(url))v.evaluateJavascript(voiceScript(),null);if(callSupported&&trusted(url))v.evaluateJavascript(callScript(),null);if(trusted(url)){v.evaluateJavascript("(function(){let m=document.querySelector('meta[name=viewport]');if(!m){m=document.createElement('meta');m.name='viewport';document.head.append(m);}m.content='width=device-width, initial-scale=1';})()",null);v.evaluateJavascript(communityScript(),null);v.evaluateJavascript(friendsScript(),result->openNotificationChats());}if(!failed&&overlay!=null){overlay.animate().alpha(0f).setDuration(250).withEndAction(()->{if(!failed&&overlay!=null)overlay.setVisibility(View.GONE);}).start();}}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())showError();}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame())showError();}
  });
  overlay=new LinearLayout(this);overlay.setOrientation(LinearLayout.VERTICAL);overlay.setGravity(Gravity.CENTER);overlay.setBackgroundColor(0xff101018);overlay.setPadding(dp(24),dp(24),dp(24),dp(24));root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));setContentView(root);if(acceptedPolicy())notifyFirstLaunch();else showConsent();
 }
 private void readPolicy(String filename,String title){
  try(java.io.InputStream in=getAssets().open("policies/"+filename);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
   byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
   ScrollView scroll=new ScrollView(this);TextView body=new TextView(this);body.setPadding(dp(20),dp(12),dp(20),dp(12));body.setTextSize(14);body.setText(out.toString("UTF-8"));body.setTextIsSelectable(true);scroll.addView(body);
   new android.app.AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton("Close",null).show();
  }catch(Exception e){Toast.makeText(this,"Policy unavailable. Do not proceed until it is available.",Toast.LENGTH_LONG).show();}
 }
 private void showConsent(){
  overlay.animate().cancel();overlay.setAlpha(1f);overlay.setVisibility(View.VISIBLE);overlay.removeAllViews();
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
  LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setGravity(Gravity.CENTER_HORIZONTAL);content.setPadding(dp(8),dp(8),dp(8),dp(8));scroll.addView(content);
  TextView brand=label("V E I L",30,0xffB5A0FF);brand.setTypeface(null,Typeface.BOLD);content.addView(brand);
  content.addView(label("Before you enter",23,0xffF4F1FF));
  TextView summary=label("Adults only (18+). This is an experimental beta, not an independently audited secure messenger. Direct calls may expose your IP address. Recipients can save copies. Public communities are currently disabled.",15,0xffF4F1FF);summary.setPadding(0,dp(16),0,dp(12));content.addView(summary);
  String[] names={"Privacy notice (draft)","Beta terms (draft)","Community rules (draft)"};String[] paths={"PRIVACY.md","TERMS.md","COMMUNITY_RULES.md"};
  for(int i=0;i<names.length;i++){final String file=paths[i],title=names[i];Button open=new Button(this);open.setText(title);open.setOnClickListener(v->readPolicy(file,title));content.addView(open,new LinearLayout.LayoutParams(-1,-2));}
  CheckBox adult=new CheckBox(this);adult.setText("I confirm I am at least 18 years old.");adult.setTextColor(0xffF4F1FF);content.addView(adult);
  CheckBox consent=new CheckBox(this);consent.setText("I have read the beta notices and agree to the rules and limitations.");consent.setTextColor(0xffF4F1FF);content.addView(consent);
  Button enter=new Button(this);enter.setText("Accept & enter VEIL");enter.setEnabled(false);content.addView(enter,new LinearLayout.LayoutParams(-1,-2));
  android.widget.CompoundButton.OnCheckedChangeListener listener=(button,checked)->enter.setEnabled(adult.isChecked()&&consent.isChecked());adult.setOnCheckedChangeListener(listener);consent.setOnCheckedChangeListener(listener);
  enter.setOnClickListener(v->{if(adult.isChecked()&&consent.isChecked()){enter.setEnabled(false);onboardingPrefs().edit().putInt("accepted_policy",POLICY_VERSION).apply();notifyFirstLaunch();}});
  Button exit=new Button(this);exit.setText("Decline & exit");exit.setOnClickListener(v->finish());content.addView(exit,new LinearLayout.LayoutParams(-1,-2));
  overlay.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
 }
 private void showSplash(){failed=false;overlay.animate().cancel();overlay.setAlpha(1f);overlay.setVisibility(View.VISIBLE);overlay.removeAllViews();ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.veil_logo);overlay.addView(logo,new LinearLayout.LayoutParams(dp(108),dp(108)));TextView name=label("V E I L",30,0xffB5A0FF);name.setTypeface(null,Typeface.BOLD);overlay.addView(name);overlay.addView(label("Beyond Identity",16,0xffF4F1FF));ProgressBar progress=new ProgressBar(this);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(36),dp(36));p.topMargin=dp(24);overlay.addView(progress,p);}
 private void showError(){if(isFinishing()||isDestroyed())return;failed=true;overlay.animate().cancel();overlay.setAlpha(1f);overlay.setVisibility(View.VISIBLE);overlay.removeAllViews();overlay.addView(label("Unable to connect",24,0xffF4F1FF));overlay.addView(label("Check your internet connection and try again.",16,0xffB5A0FF));Button retry=new Button(this);retry.setText("Retry");retry.setOnClickListener(v->{showSplash();web.loadUrl(HOME);});overlay.addView(retry);}
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==207){
   String id=contactRequest;androidx.webkit.JavaScriptReplyProxy reply=contactReply;contactRequest=null;contactReply=null;
   String name=null,number=null;
   if(result==RESULT_OK&&data!=null&&data.getData()!=null&&"content".equals(data.getData().getScheme())){
    try(android.database.Cursor cursor=getContentResolver().query(data.getData(),new String[]{android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER},null,null,null)){
     if(cursor!=null&&cursor.moveToFirst()){name=cursor.getString(0);number=cursor.getString(1);}
    }catch(Exception ignored){}
   }
   if(number!=null&&!number.trim().isEmpty()&&number.length()<=80&&id!=null){
    selectedContactId=id;selectedContactNumber=number;selectedContactUntil=android.os.SystemClock.elapsedRealtime()+10*60*1000L;
    if(name==null||name.trim().isEmpty())name="Friend";
    contactResult(id,reply,name.trim().substring(0,Math.min(60,name.trim().length())),true);
   }else contactResult(id,reply,"",false);
   return;
  }
  if(request==206){String code=pendingInvite;pendingInvite=null;if(code!=null&&result==RESULT_OK&&data!=null&&data.getData()!=null){String number=null;try(android.database.Cursor cursor=getContentResolver().query(data.getData(),new String[]{android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER},null,null,null)){if(cursor!=null&&cursor.moveToFirst())number=cursor.getString(0);}catch(Exception ignored){}shareInvite(code,number);}return;}
  if(request==PICK){ValueCallback<Uri[]> cb=picker;picker=null;if(cb!=null)cb.onReceiveValue(result==RESULT_OK&&data!=null&&data.getData()!=null?new Uri[]{data.getData()}:null);}
  if(request==SAVE){byte[] bytes=pendingSave;pendingSave=null;if(result==RESULT_OK&&data!=null&&data.getData()!=null&&bytes!=null){Uri uri=data.getData();new Thread(()->{boolean ok=false;try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out!=null){out.write(bytes);ok=true;}}catch(Exception ignored){}final boolean success=ok;runOnUiThread(()->Toast.makeText(this,success?"Attachment saved":"Could not save attachment",Toast.LENGTH_SHORT).show());}).start();}}
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==205){if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED){FriendNotificationJob.schedule(this);FriendPushService.sync(this);if(web!=null&&trusted(web.getUrl()))web.evaluateJavascript("if(window.__veilNotificationReady)window.__veilNotificationReady()",null);}else{FriendPushService.disable(this,getSharedPreferences(FriendNotificationJob.PREFS,MODE_PRIVATE).getString("token",""));getSharedPreferences(FriendNotificationJob.PREFS,MODE_PRIVATE).edit().putBoolean("enabled",false).putInt(NOTIFICATION_CHOICE,2).remove("token").apply();}}if(request==204){if(results.length>0)grantMic();else denyMic();}}
 @Override public void onBackPressed(){
  if(web!=null&&trusted(web.getUrl())&&overlay!=null&&overlay.getVisibility()!=View.VISIBLE){
   web.evaluateJavascript("Boolean(window.__veilMessengerBack&&window.__veilMessengerBack())", result->{if(!"true".equals(result)&&!isFinishing())super.onBackPressed();});return;
  }
  super.onBackPressed();
 }
 @Override protected void onStop(){denyMic();if(web!=null)web.evaluateJavascript("if(window.__veilEndCall)window.__veilEndCall();if(window.__veilEndFriendCall)window.__veilEndFriendCall()",null);super.onStop();}
 @Override protected void onPause(){if(voice!=null)voice.discard();super.onPause();}
 @Override public void onDestroy(){contactReply=null;contactRequest=selectedContactId=selectedContactNumber=null;denyMic();if(voice!=null)voice.discard();if(picker!=null){picker.onReceiveValue(null);picker=null;}pendingSave=null;if(web!=null){web.stopLoading();root.removeView(web);web.destroy();}super.onDestroy();}
}
