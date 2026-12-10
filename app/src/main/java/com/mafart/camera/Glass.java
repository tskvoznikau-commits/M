package com.mafart.camera;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;
final class Glass {
  static int dp(Context c,int v){ return Math.round(v*c.getResources().getDisplayMetrics().density); }
  static GradientDrawable bg(Context c,boolean on){
    GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
      on?new int[]{0xAAFFFFFF,0x55FFFFFF}:new int[]{0x55FFFFFF,0x18FFFFFF,0x30FFFFFF});
    g.setCornerRadius(dp(c,32)); g.setStroke(dp(c,1),0x88FFFFFF); return g;
  }
  static TextView button(Context c,String s,Runnable r){
    TextView t=new TextView(c); t.setText(s); t.setTextColor(-1); t.setTextSize(15); t.setGravity(Gravity.CENTER);
    t.setPadding(dp(c,16),dp(c,10),dp(c,16),dp(c,10)); t.setBackground(bg(c,false));
    t.setOnClickListener(v->r.run()); return t;
  }
}
