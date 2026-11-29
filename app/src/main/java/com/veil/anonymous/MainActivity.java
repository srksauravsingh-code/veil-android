package com.veil.anonymous;
import android.app.Activity;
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
 private LinearLayout overlay;
 private FrameLayout root;
 private boolean failed=false;
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private TextView label(String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);return t;}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  root=new FrameLayout(this);root.setBackgroundColor(0xff101018);
  if(Build.VERSION.SDK_INT>=35){root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});}
  web=new WebView(this);web.setBackgroundColor(0xff101018);root.addView(web,new FrameLayout.LayoutParams(-1,-1));
  web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();return !"https".equals(u.getScheme())||!HOST.equals(u.getHost());}
   @Override public void onPageFinished(WebView v,String url){if(!failed&&overlay!=null){overlay.animate().alpha(0f).setDuration(250).withEndAction(()->{if(!failed&&overlay!=null)overlay.setVisibility(View.GONE);}).start();}}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())showError();}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame())showError();}
  });
  overlay=new LinearLayout(this);overlay.setOrientation(LinearLayout.VERTICAL);overlay.setGravity(Gravity.CENTER);overlay.setBackgroundColor(0xff101018);overlay.setPadding(dp(24),dp(24),dp(24),dp(24));root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));setContentView(root);showSplash();web.loadUrl(HOME);
 }
 private void showSplash(){failed=false;overlay.animate().cancel();overlay.setAlpha(1f);overlay.setVisibility(View.VISIBLE);overlay.removeAllViews();ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.veil_logo);overlay.addView(logo,new LinearLayout.LayoutParams(dp(108),dp(108)));TextView name=label("V E I L",30,0xffB5A0FF);name.setTypeface(null,Typeface.BOLD);overlay.addView(name);overlay.addView(label("Beyond Identity",16,0xffF4F1FF));ProgressBar progress=new ProgressBar(this);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(36),dp(36));p.topMargin=dp(24);overlay.addView(progress,p);}
 private void showError(){if(isFinishing()||isDestroyed())return;failed=true;overlay.animate().cancel();overlay.setAlpha(1f);overlay.setVisibility(View.VISIBLE);overlay.removeAllViews();overlay.addView(label("Unable to connect",24,0xffF4F1FF));overlay.addView(label("Check your internet connection and try again.",16,0xffB5A0FF));Button retry=new Button(this);retry.setText("Retry");retry.setOnClickListener(v->{showSplash();web.loadUrl(HOME);});overlay.addView(retry);}
 @Override public void onDestroy(){if(web!=null){web.stopLoading();root.removeView(web);web.destroy();}super.onDestroy();}
}
