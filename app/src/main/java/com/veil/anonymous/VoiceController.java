package com.veil.anonymous;
import android.Manifest;
import android.app.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.util.Base64;
import android.webkit.WebView;
import android.widget.Toast;
import androidx.webkit.*;
import org.json.JSONObject;
import java.io.*;
import java.util.Collections;

final class VoiceController {
 private final Activity activity;
 private static final String ORIGIN="https://veil-anonymous-chat-lemon.vercel.app";
 private static final int MAX_BYTES=512000;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private MediaRecorder recorder;
 private MediaPlayer player;
 private File recording,playFile;
 private AlertDialog dialog;
 private JavaScriptReplyProxy pending;
 private Runnable timeout;
 VoiceController(Activity a){activity=a;}
 void attach(WebView web){attachBridge(web,"VeilVoice");attachBridge(web,"VeilFriendVoice");}
 private void attachBridge(WebView web,String bridgeName){
  WebViewCompat.addWebMessageListener(web,bridgeName,Collections.singleton(ORIGIN),(view,message,origin,main,reply)->{
   if(!main||!ORIGIN.equals(origin.toString())||!trusted(view.getUrl()))return;
   activity.runOnUiThread(()->{
    if(activity.isFinishing()||activity.isDestroyed())return;
    try{
     String raw=message.getData();if(raw==null||raw.length()>700000)return;
     JSONObject o=new JSONObject(raw);String action=o.getString("action");
     if("cancel".equals(action)){discard();}
     else if("record".equals(action)){if(dialog!=null||recorder!=null){answer(reply,"cancelled",null);return;}askRecord(reply);}
     else if("play".equals(action)&&dialog==null&&recorder==null){String data=o.getString("data");if(data.length()>690000)return;byte[] b=Base64.decode(data,Base64.DEFAULT);if(!valid(b))return;askPlay(b);}
    }catch(Exception e){toast("Voice request unavailable");}
   });
  });
 }
 private boolean trusted(String url){try{Uri u=Uri.parse(url);return "https".equals(u.getScheme())&&"veil-anonymous-chat-lemon.vercel.app".equals(u.getHost())&&(u.getPort()==-1||u.getPort()==443);}catch(Exception e){return false;}}
 private void toast(String s){Toast.makeText(activity,s,Toast.LENGTH_SHORT).show();}
 private void answer(JavaScriptReplyProxy reply,String action,String data){try{JSONObject j=new JSONObject();j.put("action",action);if(data!=null)j.put("data",data);reply.postMessage(j.toString());}catch(Exception ignored){}}
 private void askRecord(JavaScriptReplyProxy reply){
  if(activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},203);answer(reply,"cancelled",null);toast("Grant microphone access, then tap Record again.");return;}
  pending=reply;
  dialog=new AlertDialog.Builder(activity).setTitle("Record a voice message?").setMessage("Microphone will record for up to 30 seconds. Nothing is sent until you confirm.").setNegativeButton("Cancel",(d,w)->{dialog=null;pending=null;answer(reply,"cancelled",null);}).setPositiveButton("Start",(d,w)->{dialog=null;begin(reply);}).setOnCancelListener(d->{dialog=null;pending=null;answer(reply,"cancelled",null);}).create();dialog.show();
 }
 private void begin(JavaScriptReplyProxy reply){
  pending=reply;
  try{recording=File.createTempFile("veil_record_",".m4a",activity.getCacheDir());recorder=new MediaRecorder();recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioSamplingRate(16000);recorder.setAudioEncodingBitRate(48000);recorder.setOutputFile(recording.getAbsolutePath());recorder.prepare();recorder.start();
   dialog=new AlertDialog.Builder(activity).setTitle("Recording…").setMessage("Maximum 30 seconds. Stop to preview or discard.").setNegativeButton("Discard",(d,w)->discard()).setPositiveButton("Stop",(d,w)->finishRecording()).setCancelable(false).create();dialog.show();
   timeout=()->finishRecording();handler.postDelayed(timeout,30000);
  }catch(Exception e){discard();toast("Unable to record");}
 }
 private void finishRecording(){
  if(recorder==null)return;
  if(timeout!=null)handler.removeCallbacks(timeout);timeout=null;
  closeDialog();boolean ok=true;try{recorder.stop();}catch(Exception e){ok=false;}finally{recorder.release();recorder=null;}
  if(!ok||recording==null||recording.length()>MAX_BYTES||recording.length()<12){discard();toast("Recording too short or unavailable");return;}
  dialog=new AlertDialog.Builder(activity).setTitle("Voice message ready").setMessage("Preview before sending.").setNeutralButton("Preview",null).setNegativeButton("Discard",(d,w)->discard()).setPositiveButton("Send",(d,w)->send()).setOnCancelListener(d->discard()).create();dialog.show();
  dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{try{stopPlayer();player=new MediaPlayer();player.setDataSource(recording.getAbsolutePath());player.setOnCompletionListener(p->stopPlayer());player.prepare();player.start();}catch(Exception e){stopPlayer();toast("Preview unavailable");}});
 }
 private static boolean valid(byte[] b){return b.length>=12&&b.length<=MAX_BYTES&&b[4]=='f'&&b[5]=='t'&&b[6]=='y'&&b[7]=='p';}
 private void send(){JavaScriptReplyProxy reply=pending;pending=null;try{byte[] bytes=read(recording);if(!valid(bytes))throw new IOException();answer(reply,"recorded",Base64.encodeToString(bytes,Base64.NO_WRAP));}catch(Exception e){answer(reply,"cancelled",null);toast("Unable to prepare recording");}finally{discard();}}
 private byte[] read(File f)throws IOException{try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>MAX_BYTES)throw new IOException();}return out.toByteArray();}}
 private void askPlay(byte[] b){dialog=new AlertDialog.Builder(activity).setTitle("Play received voice message?").setMessage("Audio may contain unexpected content.").setNegativeButton("Cancel",(d,w)->{dialog=null;}).setPositiveButton("Play",(d,w)->{dialog=null;play(b);}).setOnCancelListener(d->{dialog=null;}).create();dialog.show();}
 private void play(byte[] b){try{stopPlayer();playFile=File.createTempFile("veil_play_",".m4a",activity.getCacheDir());try(OutputStream out=new FileOutputStream(playFile)){out.write(b);}player=new MediaPlayer();player.setDataSource(playFile.getAbsolutePath());player.setOnCompletionListener(p->{stopPlayer();closeDialog();});player.prepare();player.start();dialog=new AlertDialog.Builder(activity).setTitle("Playing voice message").setMessage("VEIL · private playback").setNegativeButton("Stop",(d,w)->{stopPlayer();dialog=null;}).setOnCancelListener(d->{stopPlayer();dialog=null;}).create();dialog.show();}catch(Exception e){stopPlayer();toast("Unable to play voice message");}}
 private void closeDialog(){if(dialog!=null){AlertDialog d=dialog;dialog=null;d.dismiss();}}
 private void stopPlayer(){if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}if(playFile!=null){playFile.delete();playFile=null;}}
 void discard(){if(timeout!=null)handler.removeCallbacks(timeout);timeout=null;closeDialog();stopPlayer();if(recorder!=null){try{recorder.stop();}catch(Exception ignored){}recorder.release();recorder=null;}if(recording!=null){recording.delete();recording=null;}if(pending!=null){answer(pending,"cancelled",null);pending=null;}}
}