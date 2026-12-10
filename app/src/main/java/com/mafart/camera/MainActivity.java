package com.mafart.camera;
import android.Manifest;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.camera.core.*;
import androidx.camera.mlkit.vision.MlKitAnalyzer;
import androidx.camera.video.*;
import androidx.camera.view.*;
import androidx.camera.view.video.AudioConfig;
import com.google.mlkit.vision.face.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.Executor;

public class MainActivity extends ComponentActivity {
  static final int VIDEO=0,PHOTO=1,PORTRAIT=2;
  int mode=PHOTO; boolean portraitVideo,front,busy,started;
  LifecycleCameraController cam; Recording rec; FaceDetector detector;
  final List<Rect> faces=new ArrayList<>();
  View overlay,shutter; LinearLayout top,sub; TextView timer;

  @Override protected void onCreate(Bundle b){
    super.onCreate(b);
    String a=getIntent().getAction();
    if(MediaStore.ACTION_VIDEO_CAPTURE.equals(a)||MediaStore.INTENT_ACTION_VIDEO_CAMERA.equals(a)) mode=VIDEO;
    List<String> p=new ArrayList<>(Arrays.asList(Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO));
    if(Build.VERSION.SDK_INT<29) p.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
    boolean all=true; for(String s:p) all&=granted(s);
    if(all) start(); else requestPermissions(p.toArray(new String[0]),1);
  }
  boolean granted(String p){ return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED; }
  @Override public void onRequestPermissionsResult(int c,String[] p,int[] r){
    super.onRequestPermissionsResult(c,p,r);
    if(started) return;
    if(granted(Manifest.permission.CAMERA)&&(Build.VERSION.SDK_INT>=29||granted(Manifest.permission.WRITE_EXTERNAL_STORAGE))) start();
    else new AlertDialog.Builder(this).setTitle("MafartCamera")
      .setMessage("Извини, без доступа мы не сможем работать. До свидания!")
      .setCancelable(false).setPositiveButton("Пока",(d,w)->finishAndRemoveTask()).show();
  }

  int dp(int v){ return Glass.dp(this,v); }
  FrameLayout.LayoutParams at(int w,int h,int g,int margin){
    FrameLayout.LayoutParams l=new FrameLayout.LayoutParams(w,h,g); l.setMargins(dp(12),dp(margin),dp(12),dp(margin)); return l;
  }

  void start(){
    started=true;
    FrameLayout root=new FrameLayout(this); root.setBackgroundColor(Color.BLACK);
    PreviewView view=new PreviewView(this);
    FrameLayout.LayoutParams area=new FrameLayout.LayoutParams(-1,-1); area.bottomMargin=dp(140);
    root.addView(view,area);
    overlay=new View(this){ final Paint q=new Paint(1);
      @Override protected void onDraw(Canvas c){
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(dp(3)); q.setColor(Color.YELLOW);
        if(mode==PORTRAIT&&!busy&&rec==null) for(Rect r:faces) c.drawRect(r,q);
      }};
    root.addView(overlay,new FrameLayout.LayoutParams(area));
    top=new LinearLayout(this); root.addView(top,at(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL,40));
    timer=Glass.button(this,"● Запись",()->{}); timer.setVisibility(View.GONE);
    root.addView(timer,at(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL,100));
    sub=new LinearLayout(this); root.addView(sub,at(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,150));
    FrameLayout bar=new FrameLayout(this); bar.setBackground(Glass.bg(this,false));
    root.addView(bar,at(-1,dp(116),Gravity.BOTTOM,12));
    bar.addView(Glass.button(this,"🖼",()->{ if(rec==null) startActivity(new Intent(this,GalleryActivity.class)); }),at(dp(64),dp(64),Gravity.START|Gravity.CENTER_VERTICAL,0));
    bar.addView(Glass.button(this,"🔄",this::flip),at(dp(64),dp(64),Gravity.END|Gravity.CENTER_VERTICAL,0));
    shutter=new View(this){ final Paint q=new Paint(1);
      @Override protected void onDraw(Canvas c){
        float m=getWidth()/2f; boolean video=mode==VIDEO;
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(dp(4)); q.setColor(Color.WHITE); c.drawCircle(m,m,m-dp(3),q);
        q.setStyle(Paint.Style.FILL); q.setColor(video?Color.RED:mode==PORTRAIT?0xFF1E70FF:Color.WHITE);
        if(rec!=null){ q.setColor(Color.RED); c.drawRoundRect(m*.6f,m*.6f,m*1.4f,m*1.4f,dp(6),dp(6),q); return; }
        c.drawCircle(m,m,m-dp(10),q);
        if(mode==PORTRAIT){ q.setTextSize(m*.8f); q.setTextAlign(Paint.Align.CENTER); c.drawText("🙂",m,m*1.28f,q); }
      }};
    shutter.setOnClickListener(v->shoot());
    bar.addView(shutter,at(dp(80),dp(80),Gravity.CENTER,0));
    setContentView(root);

    cam=new LifecycleCameraController(this);
    detector=FaceDetection.getClient(new FaceDetectorOptions.Builder().setMinFaceSize(.08f).build());
    Executor main=getMainExecutor();
    cam.setImageAnalysisAnalyzer(main,new MlKitAnalyzer(Collections.singletonList(detector),
      ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,main,res->{
        faces.clear(); List<Face> found=res.getValue(detector);
        if(found!=null) for(Face f:found) faces.add(f.getBoundingBox());
        overlay.invalidate();
      }));
    apply(); cam.bindToLifecycle(this); view.setController(cam);
  }

  void apply(){
    int use=mode==VIDEO?CameraController.VIDEO_CAPTURE:CameraController.IMAGE_CAPTURE;
    if(mode==PORTRAIT) use=CameraController.IMAGE_ANALYSIS|(portraitVideo?0:CameraController.IMAGE_CAPTURE);
    cam.setEnabledUseCases(use);
    faces.clear(); top.removeAllViews(); sub.removeAllViews();
    String[] names={"Видео","Фото","Портрет"};
    for(int i=0;i<3;i++){ int m=i; chip(top,names[i],mode==i,()->mode=m); }
    if(mode==PORTRAIT){ chip(sub,"Фото",!portraitVideo,()->portraitVideo=false); chip(sub,"Видео",portraitVideo,()->portraitVideo=true); }
    overlay.invalidate(); shutter.invalidate();
  }
  void chip(LinearLayout l,String s,boolean on,Runnable r){
    TextView t=Glass.button(this,s,()->{ if(rec==null&&!busy){ r.run(); apply(); } });
    t.setBackground(Glass.bg(this,on)); l.addView(t);
  }
  void flip(){
    if(rec!=null||busy) return;
    CameraSelector s=front?CameraSelector.DEFAULT_BACK_CAMERA:CameraSelector.DEFAULT_FRONT_CAMERA;
    try{ if(cam.hasCamera(s)){ cam.setCameraSelector(s); front=!front; } }catch(IllegalStateException e){ toast("Камера ещё загружается"); }
  }
  void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
  ContentValues values(String mime,String ext){
    ContentValues v=new ContentValues();
    v.put(MediaStore.MediaColumns.DISPLAY_NAME,"MAF_"+System.currentTimeMillis()+ext);
    v.put(MediaStore.MediaColumns.MIME_TYPE,mime);
    if(Build.VERSION.SDK_INT>=29) v.put(MediaStore.MediaColumns.RELATIVE_PATH,"DCIM/MafartCamera");
    return v;
  }

  void shoot(){
    try{
      if(rec!=null){ rec.stop(); return; }
      if(mode==VIDEO||(mode==PORTRAIT&&portraitVideo)) record(); else photo();
    }catch(Exception e){ busy=false; toast("Ошибка камеры: "+e.getMessage()); }
  }
  void photo(){
    if(busy) return; busy=true; overlay.invalidate();
    cam.takePicture(new ImageCapture.OutputFileOptions.Builder(getContentResolver(),
      MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values("image/jpeg",".jpg")).build(),getMainExecutor(),
      new ImageCapture.OnImageSavedCallback(){
        public void onImageSaved(ImageCapture.OutputFileResults r){
          busy=false; toast("Фото в галерее");
          if(MediaStore.ACTION_IMAGE_CAPTURE.equals(getIntent().getAction())) giveBack(r.getSavedUri());
        }
        public void onError(ImageCaptureException e){ busy=false; toast("Не удалось: "+e.getMessage()); }
      });
  }
  void giveBack(Uri saved){
    Uri out=getIntent().getParcelableExtra(MediaStore.EXTRA_OUTPUT);
    try(InputStream in=getContentResolver().openInputStream(saved)){
      Intent res=new Intent();
      if(out!=null) try(OutputStream o=getContentResolver().openOutputStream(out)){
        byte[] buf=new byte[8192]; for(int n;(n=in.read(buf))>0;) o.write(buf,0,n);
      } else {
        BitmapFactory.Options opt=new BitmapFactory.Options(); opt.inSampleSize=16;
        res.putExtra("data",BitmapFactory.decodeStream(in,null,opt));
      }
      setResult(RESULT_OK,res); finish();
    }catch(IOException e){ toast("Не удалось передать фото"); }
  }
  void record(){
    cam.setEnabledUseCases(CameraController.VIDEO_CAPTURE);
    MediaStoreOutputOptions o=new MediaStoreOutputOptions.Builder(getContentResolver(),MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
      .setContentValues(values("video/mp4",".mp4")).build();
    rec=cam.startRecording(o,AudioConfig.create(granted(Manifest.permission.RECORD_AUDIO)),getMainExecutor(),e->{
      if(e instanceof VideoRecordEvent.Status){
        long s=e.getRecordingStats().getRecordedDurationNanos()/1000000000L;
        timer.setText(String.format("● %02d:%02d",s/60,s%60));
      }
      if(e instanceof VideoRecordEvent.Finalize){
        VideoRecordEvent.Finalize f=(VideoRecordEvent.Finalize)e;
        rec=null; timer.setVisibility(View.GONE); apply();
        toast(f.hasError()?"Ошибка записи "+f.getError():"Видео в галерее");
        if(!f.hasError()&&MediaStore.ACTION_VIDEO_CAPTURE.equals(getIntent().getAction())){
          setResult(RESULT_OK,new Intent().setData(f.getOutputResults().getOutputUri()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); finish();
        }
      }
    });
    timer.setVisibility(View.VISIBLE); overlay.invalidate(); shutter.invalidate();
  }
  @Override protected void onStop(){ if(rec!=null) rec.stop(); super.onStop(); }
}
