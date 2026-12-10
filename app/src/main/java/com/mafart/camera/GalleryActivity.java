package com.mafart.camera;
import android.app.Activity;
import android.content.ContentUris;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.util.*;

public class GalleryActivity extends Activity {
  final List<Uri> items=new ArrayList<>(); final List<Boolean> videos=new ArrayList<>();
  int i; float x,y; ImageView image; VideoView player; SeekBar seek; TextView play,count; LinearLayout controls;
  final Handler h=new Handler(Looper.getMainLooper());
  final Runnable tick=new Runnable(){ public void run(){
    seek.setProgress(player.getCurrentPosition()); play.setText(player.isPlaying()?"⏸":"▶"); h.postDelayed(this,250); }};

  @Override protected void onCreate(Bundle b){
    super.onCreate(b);
    try(Cursor c=getContentResolver().query(MediaStore.Files.getContentUri("external"),new String[]{"_id","media_type"},
        "_display_name LIKE 'MAF!_%' ESCAPE '!' AND media_type IN (1,3)",null,"date_added DESC")){
      while(c!=null&&c.moveToNext()){
        boolean v=c.getInt(1)==3;
        items.add(ContentUris.withAppendedId(v?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI,c.getLong(0)));
        videos.add(v);
      }
    }
    FrameLayout root=new FrameLayout(this); root.setBackgroundColor(0xFF000000);
    image=new ImageView(this); root.addView(image,new FrameLayout.LayoutParams(-1,-1));
    player=new VideoView(this); root.addView(player,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
    count=Glass.button(this,"✕ Выйти",this::finish);
    FrameLayout.LayoutParams t=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START); t.setMargins(30,100,0,0); root.addView(count,t);
    controls=new LinearLayout(this); controls.setBackground(Glass.bg(this,false)); controls.setGravity(Gravity.CENTER_VERTICAL);
    play=Glass.button(this,"▶",()->{ if(player.isPlaying()) player.pause(); else player.start(); });
    seek=new SeekBar(this);
    seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
      public void onProgressChanged(SeekBar s,int p,boolean user){ if(user) player.seekTo(p); }
      public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){} });
    controls.addView(play); controls.addView(seek,new LinearLayout.LayoutParams(0,-2,1));
    root.addView(controls,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
    player.setOnPreparedListener(m->{ seek.setMax(player.getDuration()); player.start(); });
    setContentView(root); show();
  }
  void show(){
    player.stopPlayback(); h.removeCallbacks(tick);
    boolean v=!items.isEmpty()&&videos.get(i);
    image.setVisibility(v?View.GONE:View.VISIBLE);
    player.setVisibility(v?View.VISIBLE:View.GONE); controls.setVisibility(v?View.VISIBLE:View.GONE);
    count.setText(items.isEmpty()?"✕ Пока пусто":"✕  "+(i+1)+" / "+items.size());
    if(items.isEmpty()) return;
    if(v){ player.setVideoURI(items.get(i)); h.post(tick); } else image.setImageURI(items.get(i));
  }
  @Override public boolean dispatchTouchEvent(MotionEvent e){
    if(e.getAction()==MotionEvent.ACTION_DOWN){ x=e.getX(); y=e.getY(); }
    if(e.getAction()==MotionEvent.ACTION_UP&&y<getWindow().getDecorView().getHeight()*.8f){
      float d=e.getX()-x; int n=i+(d<0?1:-1);
      if(Math.abs(d)>150&&n>=0&&n<items.size()){ i=n; show(); return true; }
    }
    return super.dispatchTouchEvent(e);
  }
  @Override protected void onDestroy(){ h.removeCallbacks(tick); super.onDestroy(); }
}
