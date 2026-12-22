package com.bmtd.driveos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/**
 * Animated visual preview of an automotive instrument cluster.
 * Values are explicitly simulated until a real OBD-II adapter is integrated.
 */
public class InstrumentClusterView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF();
    private long startTime;
    private float density;
    private int accent = 0xFFC000F0;
    private boolean obdDataAvailable = false;
    private float obdSpeed, obdRpm, obdCoolant, obdVoltage;

    public InstrumentClusterView(Context c) { super(c); init(); }
    public InstrumentClusterView(Context c, AttributeSet a) { super(c, a); init(); }
    public InstrumentClusterView(Context c, AttributeSet a, int s) { super(c, a, s); init(); }

    public void setAccentColor(int color) { accent = color; invalidate(); }
    public void setObdValues(float speed, float rpm, float coolant, float voltage) {
        obdDataAvailable = true;
        obdSpeed = speed; obdRpm = rpm; obdCoolant = coolant; obdVoltage = voltage;
        invalidate();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        startTime = System.currentTimeMillis();
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }
    private float dp(float v) { return v * density; }
    private void color(int c) { p.setColor(c); p.setStyle(Paint.Style.FILL); p.setStrokeWidth(dp(1)); }
    private void text(Canvas c, String s, float x, float y, float size, int col, boolean bold, Paint.Align align) {
        color(col); p.setTextSize(dp(size)); p.setTypeface(bold ? Typeface.create("sans-serif-condensed", Typeface.BOLD) : Typeface.create("sans-serif", Typeface.NORMAL)); p.setTextAlign(align); c.drawText(s,x,y,p);
    }
    private void arc(Canvas c, float cx, float cy, float radius, float start, float sweep, int col, float stroke) {
        color(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(stroke)); p.setStrokeCap(Paint.Cap.ROUND);
        arc.set(cx-radius,cy-radius,cx+radius,cy+radius); c.drawArc(arc,start,sweep,false,p); p.setStyle(Paint.Style.FILL);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w=getWidth()/density, h=getHeight()/density;
        canvas.save(); canvas.scale(density,density);
        color(0xFF151923); canvas.drawRect(0,0,w,h,p);
        color(0xFF252D39); canvas.drawRect(0,0,w,dp(2),p);
        float t=(System.currentTimeMillis()-startTime)/1000f;
        float speed= Math.max(0, 34 + 18*(float)Math.sin(t*1.25));
        float rpm= Math.max(700, 1850 + 650*(float)Math.sin(t*1.05+0.7));
        float temp=88 + 2*(float)Math.sin(t*.35);
        float volt=13.8f + .15f*(float)Math.sin(t*.6);

        text(canvas,"INSTRUMENTOS DO VEÍCULO",dp(14),dp(17),9,0xFF8791A2,true,Paint.Align.LEFT);
        text(canvas,obdDataAvailable ? "OBD-II • DADOS REAIS" : "SIMULAÇÃO • OBD-II OFFLINE",w-dp(14),dp(17),9,obdDataAvailable ? 0xFF8BC34A : 0xFFFFB36B,true,Paint.Align.RIGHT);

        float gaugeY=h*.59f;
        float leftX=w*.23f, rightX=w*.56f;
        float r=Math.min(h*.39f,w*.15f);
        // Speed gauge
        arc(canvas,leftX,gaugeY,r,-210,240,0xFF303746,7);
        arc(canvas,leftX,gaugeY,r,-210,240*(speed/220f),accent,7);
        text(canvas,"VELOCIDADE",leftX,gaugeY-r*.55f,9,0xFF9AA5B5,true,Paint.Align.CENTER);
        text(canvas,String.format(java.util.Locale.US,"%03d",(int)speed),leftX,gaugeY+dp(5),Math.min(28,r*1.1f),0xFFFFFFFF,true,Paint.Align.CENTER);
        text(canvas,"km/h",leftX,gaugeY+dp(20),10,accent,true,Paint.Align.CENTER);
        text(canvas,"0      100      220",leftX,gaugeY+r*.72f,7,0xFF8791A2,false,Paint.Align.CENTER);
        // Tachometer
        arc(canvas,rightX,gaugeY,r,-210,240,0xFF303746,7);
        arc(canvas,rightX,gaugeY,r,-210,240*(rpm/8000f),accent,7);
        text(canvas,"ROTAÇÃO",rightX,gaugeY-r*.55f,9,0xFF9AA5B5,true,Paint.Align.CENTER);
        text(canvas,String.format(java.util.Locale.US,"%1.1f",(rpm/1000f)),rightX,gaugeY+dp(5),Math.min(28,r*1.1f),0xFFFFFFFF,true,Paint.Align.CENTER);
        text(canvas,"x1000 rpm",rightX,gaugeY+dp(20),9,accent,true,Paint.Align.CENTER);
        text(canvas,"0       4       8",rightX,gaugeY+r*.72f,7,0xFF8791A2,false,Paint.Align.CENTER);

        float infoX=w*.78f;
        color(0xFF303746); canvas.drawRect(infoX-dp(1),dp(26),infoX-dp(1)+dp(1),h-dp(12),p);
        text(canvas,"TEMP. MOTOR",infoX,dp(38),8,0xFF8791A2,true,Paint.Align.CENTER);
        text(canvas,String.format(java.util.Locale.US,"%02.0f °C",temp),infoX,dp(57),16,0xFFFFFFFF,true,Paint.Align.CENTER);
        text(canvas,"BATERIA",infoX,dp(78),8,0xFF8791A2,true,Paint.Align.CENTER);
        text(canvas,String.format(java.util.Locale.US,"%.1f V",volt),infoX,dp(97),16,0xFFFFFFFF,true,Paint.Align.CENTER);
        text(canvas,"MARCHA  --",infoX,h-dp(12),9,0xFF9AA5B5,true,Paint.Align.CENTER);
        canvas.restore();
        postInvalidateDelayed(50);
    }
}
