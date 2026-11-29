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
  super.onCreate(b);
  root=new FrameLayout(this);root.setBackgroundColor(0xff101018);
  if(Build.VERSION.SDK_INT>=35){root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});}
  web=new WebView(this);web.setBackgroundColor(0xff101018);root.addView(web,new FrameLayout.LayoutParams(-1,-1));
  web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  callSupported=true;web.getSettings().setMediaPlaybackRequiresUserGesture(false);
  attachmentSupport=WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER);
  if(attachmentSupport){
   voice=new VoiceController(this);voice.attach(web);
   WebViewCompat.addWebMessageListener(web,"VeilFileSave",java.util.Collections.singleton("https://"+HOST),(view,message,origin,mainFrame,reply)->{
    if(!mainFrame||!trusted(origin.toString())||!trusted(view.getUrl())||pendingSave!=null)return;
    try{
     String raw=message.getData();if(raw==null||raw.length()>2700000)return;
     JSONObject obj=new JSONObject(raw);String name=obj.getString("name"),data=obj.getString("data");
     if(!name.matches("VEIL-attachment[.](jpg|png|webp|pdf|txt)")||data.length()>2600000)return;
     byte[] bytes=Base64.decode(data,Base64.DEFAULT);if(bytes.length>1900000)return;
     new android.app.AlertDialog.Builder(this).setTitle("Save attachment?").setMessage("Choose where to save "+name+". Only open files you trust.").setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
      if(pendingSave!=null)return;pendingSave=bytes;
      Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/octet-stream");i.putExtra(Intent.EXTRA_TITLE,name);
      try{startActivityForResult(i,SAVE);}catch(Exception e){pendingSave=null;Toast.makeText(this,"File saving unavailable",Toast.LENGTH_SHORT).show();}
     }).show();
    }catch(Exception e){Toast.makeText(this,"Attachment rejected",Toast.LENGTH_SHORT).show();}
   });
   web.getSettings().setUserAgentString(web.getSettings().getUserAgentString().replace("; wv)","; VEIL/2.0-rc2)"));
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
    i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png","image/webp","application/pdf","text/plain"});
    try{startActivityForResult(i,PICK);}catch(Exception e){picker=null;cb.onReceiveValue(null);}return true;
   }
  });
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();return !"https".equals(u.getScheme())||!HOST.equals(u.getHost());}
   @Override public void onPageFinished(WebView v,String url){if(attachmentSupport&&trusted(url)){v.evaluateJavascript("(function(){if(window.__veilSavePatched)return;window.__veilSavePatched=true;const blobs=new Map(),create=URL.createObjectURL.bind(URL),revoke=URL.revokeObjectURL.bind(URL);URL.createObjectURL=function(b){const u=create(b);if(b instanceof Blob&&b.size<=1900000&&blobs.size<8)blobs.set(u,b);return u;};URL.revokeObjectURL=function(u){blobs.delete(u);return revoke(u);};const old=HTMLAnchorElement.prototype.click;HTMLAnchorElement.prototype.click=function(){if(this.href.startsWith('blob:')&&/^VEIL-attachment[.](jpg|png|webp|pdf|txt)$/.test(this.download)){const name=this.download;Promise.resolve(blobs.get(this.href)).then(b=>{if(!b||b.size>1900000)throw Error('File unavailable');const reader=new FileReader();reader.onload=()=>VeilFileSave.postMessage(JSON.stringify({name,data:reader.result.split(',')[1]}));reader.readAsDataURL(b)}).catch(()=>alert('Unable to save attachment'));return;}return old.call(this);};})()",null);}if(voice!=null&&trusted(url))v.evaluateJavascript(voiceScript(),null);if(callSupported&&trusted(url))v.evaluateJavascript(callScript(),null);if(trusted(url))v.evaluateJavascript(communityScript(),null);if(!failed&&overlay!=null){overlay.animate().alpha(0f).setDuration(250).withEndAction(()->{if(!failed&&overlay!=null)overlay.setVisibility(View.GONE);}).start();}}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())showError();}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame())showError();}
  });
  overlay=new LinearLayout(this);overlay.setOrientation(LinearLayout.VERTICAL);overlay.setGravity(Gravity.CENTER);overlay.setBackgroundColor(0xff101018);overlay.setPadding(dp(24),dp(24),dp(24),dp(24));root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));setContentView(root);showConsent();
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
  enter.setOnClickListener(v->{if(adult.isChecked()&&consent.isChecked()){showSplash();web.loadUrl(HOME);}});
  Button exit=new Button(this);exit.setText("Decline & exit");exit.setOnClickListener(v->finish());content.addView(exit,new LinearLayout.LayoutParams(-1,-2));
  overlay.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
 }
 private void showSplash(){failed=false;overlay.animate().cancel();overlay.setAlpha(1f);overlay.setVisibility(View.VISIBLE);overlay.removeAllViews();ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.veil_logo);overlay.addView(logo,new LinearLayout.LayoutParams(dp(108),dp(108)));TextView name=label("V E I L",30,0xffB5A0FF);name.setTypeface(null,Typeface.BOLD);overlay.addView(name);overlay.addView(label("Beyond Identity",16,0xffF4F1FF));ProgressBar progress=new ProgressBar(this);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(36),dp(36));p.topMargin=dp(24);overlay.addView(progress,p);}
 private void showError(){if(isFinishing()||isDestroyed())return;failed=true;overlay.animate().cancel();overlay.setAlpha(1f);overlay.setVisibility(View.VISIBLE);overlay.removeAllViews();overlay.addView(label("Unable to connect",24,0xffF4F1FF));overlay.addView(label("Check your internet connection and try again.",16,0xffB5A0FF));Button retry=new Button(this);retry.setText("Retry");retry.setOnClickListener(v->{showSplash();web.loadUrl(HOME);});overlay.addView(retry);}
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==PICK){ValueCallback<Uri[]> cb=picker;picker=null;if(cb!=null)cb.onReceiveValue(result==RESULT_OK&&data!=null&&data.getData()!=null?new Uri[]{data.getData()}:null);}
  if(request==SAVE){byte[] bytes=pendingSave;pendingSave=null;if(result==RESULT_OK&&data!=null&&data.getData()!=null&&bytes!=null){Uri uri=data.getData();new Thread(()->{boolean ok=false;try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out!=null){out.write(bytes);ok=true;}}catch(Exception ignored){}final boolean success=ok;runOnUiThread(()->Toast.makeText(this,success?"Attachment saved":"Could not save attachment",Toast.LENGTH_SHORT).show());}).start();}}
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==204){if(results.length>0)grantMic();else denyMic();}}
 @Override protected void onStop(){denyMic();if(web!=null)web.evaluateJavascript("if(window.__veilEndCall)window.__veilEndCall()",null);super.onStop();}
 @Override protected void onPause(){if(voice!=null)voice.discard();super.onPause();}
 @Override public void onDestroy(){denyMic();if(voice!=null)voice.discard();if(picker!=null){picker.onReceiveValue(null);picker=null;}pendingSave=null;if(web!=null){web.stopLoading();root.removeView(web);web.destroy();}super.onDestroy();}
}
