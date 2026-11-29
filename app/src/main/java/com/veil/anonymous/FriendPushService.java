package com.veil.anonymous;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.google.android.gms.tasks.Tasks;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

public final class FriendPushService extends FirebaseMessagingService {
 private static final ExecutorService IO=Executors.newSingleThreadExecutor();
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(FriendNotificationJob.PREFS,Context.MODE_PRIVATE);}
 private static boolean enabled(Context c){SharedPreferences p=prefs(c);return p.getBoolean("enabled",false)&&p.getBoolean("push_opt_in",false)&&FriendNotificationJob.allowed(c);}
 private static JSONObject post(String token,String action,String registration)throws Exception{
  HttpURLConnection conn=(HttpURLConnection)new URL("https://xhclulqcjrlcqyutjqho.supabase.co/functions/v1/veil-friend-push").openConnection();
  try{
   conn.setRequestMethod("POST");conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(8000);conn.setReadTimeout(8000);conn.setDoOutput(true);
   conn.setRequestProperty("Content-Type","application/json");conn.setRequestProperty("Origin","https://veil-anonymous-chat-lemon.vercel.app");
   JSONObject body=new JSONObject().put("token",token).put("action",action);if(registration!=null)body.put("registration",registration);
   try(OutputStream out=conn.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
   if(conn.getResponseCode()!=200)throw new IOException("Registration unavailable");
   try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buffer=new byte[1024];int n;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>4096)throw new IOException("Response too large");}
    JSONObject result=new JSONObject(out.toString("UTF-8"));if(!result.optBoolean("ok"))throw new IOException("Denied");return result.getJSONObject("data");
   }
  }finally{conn.disconnect();}
 }
 static void sync(Context context){
  Context c=context.getApplicationContext();
  if(!enabled(c))return;
  IO.execute(()->{
   if(!enabled(c))return;
   SharedPreferences p=prefs(c);String token=p.getString("token","");
   if(!token.matches("[a-f0-9]{64}"))return;
   try{
    String registration=Tasks.await(FirebaseMessaging.getInstance().getToken(),25,TimeUnit.SECONDS);
    if(!enabled(c)||!token.equals(p.getString("token","")))return;
    JSONObject data=post(token,"register",registration);
    if(enabled(c)&&token.equals(p.getString("token","")))p.edit().putBoolean("push_registered",data.optBoolean("registered")).putBoolean("push_delivery",data.optBoolean("delivery_enabled")).apply();
   }catch(Exception e){p.edit().putBoolean("push_registered",false).putBoolean("push_delivery",false).apply();}
  });
 }
 static void disable(Context context,String token){
  Context c=context.getApplicationContext();prefs(c).edit().putBoolean("push_opt_in",false).remove("push_registered").remove("push_delivery").apply();
  IO.execute(()->{
   if(enabled(c))return;
   if(token!=null&&token.matches("[a-f0-9]{64}"))try{post(token,"remove",null);}catch(Exception ignored){}
   if(!enabled(c))try{Tasks.await(FirebaseMessaging.getInstance().deleteToken(),20,TimeUnit.SECONDS);}catch(Exception ignored){}
  });
 }
 @Override public void onNewToken(String registration){if(enabled(this))sync(this);}
 @Override public void onMessageReceived(RemoteMessage message){
  if(!enabled(this)||!"friend_message".equals(message.getData().get("kind")))return;
  String id=message.getData().get("message_id");
  if(id!=null&&id.matches("[1-9][0-9]{0,18}"))FriendNotificationJob.notifyLatest(this,id);
 }
}
