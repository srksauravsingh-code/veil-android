package com.veil.anonymous;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import org.json.JSONObject;
import java.net.*;
import java.io.*;

public class FriendNotificationJob extends JobService {
 static final int JOB_ID=7041;
 static final String PREFS="veil_friend_notifications";
 static final String CHANNEL="veil_friends";
 static final String OPEN_CHATS="com.veil.anonymous.OPEN_CHATS";
 static boolean allowed(Context c){return c.getSystemService(NotificationManager.class).areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED);}
 static void schedule(Context c){
  if(!allowed(c)||!c.getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("enabled",false))return;
  JobScheduler scheduler=c.getSystemService(JobScheduler.class);
  if(scheduler.getPendingJob(JOB_ID)==null)scheduler.schedule(new JobInfo.Builder(JOB_ID,new ComponentName(c,FriendNotificationJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15*60*1000L).build());
 }
 static synchronized void notifyLatest(Context c,String value){
  if(!allowed(c))return;
  android.content.SharedPreferences p=c.getSharedPreferences(PREFS,MODE_PRIVATE);
  if(!p.getBoolean("enabled",false))return;
  try{long id=Long.parseLong(value);if(id<=0||id<=p.getLong("last_notified",0))return;
   NotificationManager nm=c.getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Friend messages",NotificationManager.IMPORTANCE_DEFAULT));
   Intent open=new Intent(c,MainActivity.class).setAction(OPEN_CHATS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   PendingIntent intent=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_email).setContentTitle("VEIL").setContentText("You have a new friend message").setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(intent).build();
   nm.notify(7042,n);p.edit().putLong("last_notified",id).apply();
  }catch(Exception ignored){}
 }
 static void testNotification(Context c){
  if(!allowed(c)){android.widget.Toast.makeText(c,"Notification permission is disabled. Open Android settings.",android.widget.Toast.LENGTH_LONG).show();return;}
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Friend messages",NotificationManager.IMPORTANCE_DEFAULT));
  if(nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){android.widget.Toast.makeText(c,"Friend messages channel is disabled.",android.widget.Toast.LENGTH_LONG).show();return;}
  PendingIntent open=PendingIntent.getActivity(c,1,new Intent(c,MainActivity.class).setAction(OPEN_CHATS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification n=new Notification.Builder(c,CHANNEL).setContentIntent(open).setSmallIcon(android.R.drawable.ic_dialog_email).setContentTitle("VEIL notification test").setContentText("Android notification channel is working.").setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
  nm.notify(7043,n);
 }
 private volatile boolean stopped;
 @Override public boolean onStartJob(JobParameters params){stopped=false;new Thread(()->{
  HttpURLConnection connection=null;try{
   android.content.SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);String token=p.getString("token","");
   if(!p.getBoolean("enabled",false)||!token.matches("[a-f0-9]{64}")||!allowed(this))return;
   URL url=new URL("https://xhclulqcjrlcqyutjqho.supabase.co/functions/v1/veil-friends");connection=(HttpURLConnection)url.openConnection();connection.setRequestMethod("POST");connection.setConnectTimeout(10000);connection.setReadTimeout(10000);connection.setInstanceFollowRedirects(false);connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json");connection.setRequestProperty("Origin","https://veil-anonymous-chat-lemon.vercel.app");
   JSONObject request=new JSONObject();request.put("action","unread");request.put("token",token);try(OutputStream out=connection.getOutputStream()){out.write(request.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
   if(connection.getResponseCode()==200){try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[1024];int n;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>8192)throw new IOException("Oversized");}JSONObject result=new JSONObject(out.toString("UTF-8"));if(!stopped&&result.optBoolean("ok")&&token.equals(p.getString("token","")))notifyLatest(this,result.getJSONObject("data").getString("latest"));}}
  }catch(Exception ignored){}finally{if(connection!=null)connection.disconnect();if(!stopped)jobFinished(params,false);}
 }).start();return true;}
 @Override public boolean onStopJob(JobParameters params){stopped=true;return false;}
}
