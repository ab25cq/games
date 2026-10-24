package com.ab25cq.games.invaders;

import com.ab25cq.games.GameActivity;
import com.ab25cq.games.input.PlayerTouch;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.hardware.input.InputManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.LinkedHashSet;
import java.util.Locale;

public final class InvadersActivity extends GameActivity implements InputManager.InputDeviceListener {
    private GameView view;
    private InputManager inputs;
    private final LinkedHashSet<Integer> held=new LinkedHashSet<>();
    private float stick,pad,screenTarget;
    private boolean touchFire,screenActive,screenFire;
    private HorizontalPad dpad;
    private FireButton fireButton;
    private Button pauseButton,soundButton;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        inputs=(InputManager)getSystemService(INPUT_SERVICE);
        view=new GameView(this);setContentView(screen());
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private View screen() {
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0a1323);
        root.setMotionEventSplittingEnabled(true);root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
        TextView hint=new TextView(this);hint.setText("Tap ship: fire | Drag: move + fire");hint.setTextSize(12);
        hint.setTextColor(0xffb6c9df);hint.setGravity(Gravity.CENTER);root.addView(hint,new LinearLayout.LayoutParams(-1,dp(22)));
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);row.setMotionEventSplittingEnabled(true);
        row.setPadding(dp(8),0,dp(8),dp(4));
        dpad=new HorizontalPad(this);row.addView(dpad,new LinearLayout.LayoutParams(dp(104),dp(88)));
        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER);actions.setOrientation(LinearLayout.VERTICAL);
        pauseButton=button("START");soundButton=button("SND ON");pauseButton.setOnClickListener(v->action());soundButton.setOnClickListener(v->{view.sound=!view.sound;view.save();});
        actions.addView(pauseButton,new LinearLayout.LayoutParams(-1,dp(42)));actions.addView(soundButton,new LinearLayout.LayoutParams(-1,dp(42)));
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,-2,1);ap.setMargins(dp(12),0,dp(12),0);row.addView(actions,ap);
        fireButton=new FireButton(this);row.addView(fireButton,new LinearLayout.LayoutParams(dp(112),dp(80)));
        root.addView(row,new LinearLayout.LayoutParams(-1,-2));return root;
    }
    private Button button(String text) {
        Button button=new Button(this);button.setText(text);button.setTextSize(14);button.setTextColor(0xffedf5ff);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff243b54));button.setFocusable(false);
        button.setMinimumWidth(0);button.setMinWidth(0);button.setPadding(dp(3),0,dp(3),0);return button;
    }
    private void resetInput() {
        held.clear();stick=pad=0;touchFire=screenActive=screenFire=false;view.touches.clear();
        if(fireButton!=null)fireButton.setPressed(false);if(dpad!=null)dpad.invalidate();view.game.releaseInput();
    }
    private void pause() { view.game.pause();resetInput(); }
    private void action() { resetInput();view.game.action(); }
    private void begin() { if(view.game.state==Game.State.TITLE||view.game.state==Game.State.OVER||view.game.state==Game.State.PAUSED)action(); }
    private static int direction(int key) {
        return switch(key) {
            case KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_A -> -1;
            case KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_D -> 1;
            default -> 0;
        };
    }
    private static boolean fireKey(int key) {
        return key==KeyEvent.KEYCODE_BUTTON_A||key==KeyEvent.KEYCODE_BUTTON_B||key==KeyEvent.KEYCODE_BUTTON_X||key==KeyEvent.KEYCODE_SPACE||key==KeyEvent.KEYCODE_J||key==KeyEvent.KEYCODE_F;
    }
    private void input() {
        int keys=0;boolean fire=touchFire||screenActive||screenFire;
        for(int key:held) { if(direction(key)!=0)keys=direction(key);if(fireKey(key))fire=true; }
        view.game.move(screenActive?(screenTarget-view.game.playerX)/20:pad!=0?pad:keys!=0?keys:stick);view.game.shoot(fire);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if(handleMenuKey(event))return true;
        int key=event.getKeyCode();boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
        if(direction(key)!=0||fireKey(key)) {
            if(down&&event.getRepeatCount()==0)begin();
            if(down)held.add(key);else held.remove(key);input();return true;
        }
        if(key==KeyEvent.KEYCODE_BUTTON_START||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_P||key==KeyEvent.KEYCODE_ESCAPE) {
            if(down&&event.getRepeatCount()==0)action();return true;
        }
        if(key==KeyEvent.KEYCODE_BUTTON_Y||key==KeyEvent.KEYCODE_M) {
            if(down&&event.getRepeatCount()==0) { view.sound=!view.sound;view.save(); }return true;
        }
        return super.dispatchKeyEvent(event);
    }
    private float axis(MotionEvent e,int axis) {
        InputDevice d=e.getDevice();InputDevice.MotionRange r=d==null?null:d.getMotionRange(axis,e.getSource());
        float value=e.getAxisValue(axis);return Math.abs(value)>Math.max(.24f,r==null?0:r.getFlat())?value:0;
    }
    private static int heading(float x,float y) { return x>0?1:x<0?-1:0; }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if(event.isFromSource(InputDevice.SOURCE_JOYSTICK)&&event.getActionMasked()==MotionEvent.ACTION_MOVE) {
            float x=axis(event,MotionEvent.AXIS_HAT_X),y=axis(event,MotionEvent.AXIS_HAT_Y);
            if(x==0&&y==0) { x=axis(event,MotionEvent.AXIS_X);y=axis(event,MotionEvent.AXIS_Y); }
            stick=heading(x,y);input();return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
    @Override protected void onResume() { super.onResume();inputs.registerInputDeviceListener(this,null);view.running=true;view.last=0;view.invalidate(); }
    @Override protected void onPause() { pause();view.running=false;view.save();inputs.unregisterInputDeviceListener(this);super.onPause(); }
    @Override protected void onDestroy() { if(view.tone!=null)view.tone.release();super.onDestroy(); }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(view==null)return;
        if(!focus)pause();
        else if(view.getWindowInsetsController()!=null) {
            view.getWindowInsetsController().setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            view.getWindowInsetsController().hide(WindowInsets.Type.systemBars());
        }
    }
    @Override public void onInputDeviceAdded(int id) { }
    @Override public void onInputDeviceChanged(int id) { }
    @Override public void onInputDeviceRemoved(int id) { pause(); }
    private final class HorizontalPad extends View {
        final Paint p=new Paint(3);
        HorizontalPad(Context context) { super(context);setContentDescription("Ship movement pad. Hold left or right to move."); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);float w=getWidth(),h=getHeight();
            p.setColor(pad<0?0xff367f76:0xff243b54);c.drawRoundRect(0,0,w/2-2,h,dp(7),dp(7),p);
            p.setColor(pad>0?0xff367f76:0xff243b54);c.drawRoundRect(w/2+2,0,w,h,dp(7),dp(7),p);
            p.setColor(0xffedf5ff);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(24));
            c.drawText("◀",w*.25f,h*.6f,p);c.drawText("▶",w*.75f,h*.6f,p);
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int a=event.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN) { begin();getParent().requestDisallowInterceptTouchEvent(true); }
            if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)pad=0;
            else pad=event.getX()<getWidth()/2f?-1:1;
            input();invalidate();if(a==MotionEvent.ACTION_UP)performClick();return true;
        }
        @Override public boolean performClick() { super.performClick();return true; }
    }
    private final class FireButton extends Button {
        FireButton(Context context) {
            super(context);setText("FIRE");setTextSize(23);setTextColor(0xff101c30);setFocusable(false);
            setContentDescription("Fire. Hold to shoot repeatedly.");
            setBackgroundTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_pressed},new int[]{}},new int[]{0xffff905b,0xffffc45b}));
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int a=event.getActionMasked();if(a==MotionEvent.ACTION_DOWN) { begin();getParent().requestDisallowInterceptTouchEvent(true); }
            touchFire=false;
            if(a!=MotionEvent.ACTION_UP&&a!=MotionEvent.ACTION_CANCEL)for(int i=0;i<event.getPointerCount();i++) {
                if(a==MotionEvent.ACTION_POINTER_UP&&i==event.getActionIndex())continue;
                if(event.getX(i)>=0&&event.getX(i)<getWidth()&&event.getY(i)>=0&&event.getY(i)<getHeight())touchFire=true;
            }
            setPressed(touchFire);input();if(a==MotionEvent.ACTION_UP)performClick();return true;
        }
        @Override public boolean performClick() { super.performClick();return true; }
    }
    private final class GameView extends View {
        final Game game=new Game();final Paint paint=new Paint();final RectF rect=new RectF();final SharedPreferences prefs;
        ToneGenerator tone;boolean running,sound;long last;int savedHigh;final PlayerTouch touches=new PlayerTouch();
        float scale=1,ox,oy,bx,by,clock;boolean wide;
        static final int BG=0xff080f22,WHITE=0xffedf5ff,MUTED=0xff8399b6,GREEN=0xff50dfad,GOLD=0xffffc45b,CYAN=0xff76e8e3;
        final String[][] sprites={
            {"00111100","01111110","11011011","11111111","00100100","01000010"},
            {"01000010","00111100","01111110","11011011","11111111","10100101"},
            {"00111100","01111110","11111111","11011011","00111100","01100110"}
        };
        GameView(Context context) {
            super(context);setFocusableInTouchMode(true);requestFocus();prefs=getSharedPreferences("star-defender",MODE_PRIVATE);
            game.high=prefs.getInt("high",0);savedHigh=game.high;sound=prefs.getBoolean("sound",true);
            setContentDescription("STAR DEFENDER. Move left and right to destroy the invaders. Tap your ship to fire, or drag to move and fire. You can also use the movement pad and FIRE button.");
            try { tone=new ToneGenerator(AudioManager.STREAM_MUSIC,35); }catch(RuntimeException ignored) { }
        }
        void save() { prefs.edit().putInt("high",game.high).putBoolean("sound",sound).apply();savedHigh=game.high; }
        void box(Canvas c,float x,float y,float w,float h,int color) { paint.setStyle(Paint.Style.FILL);paint.setColor(color);c.drawRect(x,y,x+w,y+h,paint); }
        void text(Canvas c,String s,float x,float y,float size,int color) {
            paint.setAntiAlias(true);paint.setColor(color);paint.setTextSize(size);paint.setTypeface(Typeface.MONOSPACE);paint.setStyle(Paint.Style.FILL);c.drawText(s,x,y,paint);paint.setAntiAlias(false);
        }
        void center(Canvas c,String s,float x,float y,float size,int color) {
            paint.setTypeface(Typeface.MONOSPACE);paint.setTextSize(size);text(c,s,x-paint.measureText(s)/2,y,size,color);
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);long now=System.nanoTime();float dt=last==0?0:Math.min(.05f,(now-last)/1e9f);last=now;
            if(running) { clock+=dt;if(screenActive)input();game.update(dt); }
            if(savedHigh!=game.high)save();
            if(game.soundEvent!=0) {
                if(sound&&tone!=null)tone.startTone(switch(game.soundEvent) { case 1->ToneGenerator.TONE_PROP_BEEP;case 3,5->ToneGenerator.TONE_PROP_ACK;case 4->ToneGenerator.TONE_SUP_ERROR;default->ToneGenerator.TONE_PROP_BEEP2; },game.soundEvent==1?35:95);
                game.soundEvent=0;
            }
            c.drawColor(BG);float w=getWidth(),h=getHeight();wide=w>h;
            float vw=wide?660:464,vh=wide?604:638;
            scale=Math.min(w/vw,h/vh);ox=(w-vw*scale)/2;oy=(h-vh*scale)/2;bx=24;by=wide?82:100;
            c.save();c.translate(ox,oy);c.scale(scale,scale);
            text(c,"STAR",24,32,25,CYAN);text(c,"DEFENDER",101,32,25,WHITE);
            text(c,"SCORE "+String.format(Locale.US,"%06d",game.score),24,wide?65:76,13,WHITE);
            text(c,"WAVE "+String.format(Locale.US,"%02d",game.level),200,wide?65:76,13,GREEN);
            text(c,"LIFE "+game.lives,350,wide?65:76,13,GOLD);
            arena(c);
            if(wide) {
                text(c,"ENEMIES",470,106,12,MUTED);text(c,String.format(Locale.US,"%02d",game.remaining),470,151,38,CYAN);
                text(c,"BEST",470,198,11,MUTED);text(c,String.format(Locale.US,"%06d",game.high),470,225,23,GOLD);
                text(c,"SHIELDS",470,281,12,GREEN);text(c,"DESTRUCTIBLE",470,306,11,MUTED);
                text(c,"MYSTERY SHIP",470,358,12,0xffff9dc6);text(c,"50 - 300 PTS",470,381,11,MUTED);
                text(c,"MOVE + FIRE",470,455,13,WHITE);text(c,"A / B: FIRE",470,481,12,MUTED);
            } else {
                text(c,"ENEMIES "+game.remaining,24,609,13,CYAN);text(c,"BEST "+String.format(Locale.US,"%06d",game.high),263,609,13,GOLD);
            }
            if(game.state!=Game.State.PLAYING)overlay(c);
            c.restore();
            String p=switch(game.state) { case PLAYING->"PAUSE";case PAUSED->"RESUME";case CLEAR->"WAIT";default->"START"; };
            if(!pauseButton.getText().toString().equals(p))pauseButton.setText(p);
            String audio=sound?"SND ON":"SND OFF";if(!soundButton.getText().toString().equals(audio))soundButton.setText(audio);
            if(running)postInvalidateOnAnimation();
        }
        void arena(Canvas c) {
            c.save();c.translate(bx,by);c.clipRect(0,0,Game.W,Game.H);box(c,0,0,Game.W,Game.H,0xff0c1830);
            for(int i=0;i<46;i++) {
                float x=(i*97+13)%Game.W,y=(i*61+29)%Game.H;
                box(c,x,y,i%5==0?2:1,1,i%3==0?0xff53789d:0xff2c486a);
            }
            box(c,0,472,416,2,0xff50dfad);
            for(Game.Alien a:game.aliens)if(a.alive)alien(c,game.alienX(a),game.alienY(a),a.row);
            if(game.ufoActive) {
                float x=game.ufoX;box(c,x-12,26,24,5,0xffff9dc6);box(c,x-20,31,40,8,0xffff9dc6);
                box(c,x-14,39,28,4,0xffbd608f);for(int i=-1;i<=1;i++)box(c,x+i*10-2,33,4,3,BG);
            }
            for(int b=0;b<4;b++)for(int y=0;y<Game.COVER_H;y++)for(int x=0;x<Game.COVER_W;x++)if(game.cover[b][y][x])
                box(c,Game.coverX(b)+x*Game.CELL,Game.COVER_Y+y*Game.CELL,Game.CELL,Game.CELL,0xff43bd98);
            for(Game.Bullet b:game.bullets) {
                box(c,b.x-1,b.y-4,3,8,b.friendly?GOLD:0xffff7d9e);
                if(!b.friendly)box(c,b.x-3,b.y+(int)(clock*12)%3,6,2,0xffff7d9e);
            }
            if(game.playerAlive) {
                float x=game.playerX;
                box(c,x-14,Game.SHIP_Y,28,8,GOLD);box(c,x-10,Game.SHIP_Y-5,20,5,GOLD);
                box(c,x-3,Game.SHIP_Y-14,6,10,GOLD);box(c,x-6,Game.SHIP_Y+3,12,3,0xffb4773a);
                if(game.shield>0) {
                    paint.setColor(((int)(clock*10)%2==0)?0xff76d9ff:0xff3b83ad);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);
                    c.drawCircle(x,Game.SHIP_Y,22,paint);paint.setStyle(Paint.Style.FILL);
                }
            }
            for(Game.Burst b:game.bursts) {
                float r=3+(1-b.time/.45f)*18;
                for(int i=0;i<8;i++) { float angle=i*(float)Math.PI/4;box(c,b.x+(float)Math.cos(angle)*r,b.y+(float)Math.sin(angle)*r,3,3,b.color); }
            }
            c.restore();
        }
        void alien(Canvas c,float x,float y,int row) {
            String[] sprite=sprites[row==0?0:row<=2?1:2];int color=row==0?0xffff9dc6:row<=2?CYAN:GREEN;
            boolean step=(int)(clock*(2+(50-game.remaining)*.1f))%2==0;
            for(int yy=0;yy<sprite.length;yy++)for(int xx=0;xx<8;xx++)if(sprite[yy].charAt(xx)=='1') {
                float shift=yy==5?(step?-1:1)*(xx<4?2:-2):0;
                box(c,x-12+xx*3+shift,y-9+yy*3,3,3,color);
            }
        }
        void overlay(Canvas c) {
            float cx=bx+208,cy=by+226;paint.setColor(0xf0081326);rect.set(cx-194,cy-102,cx+194,cy+102);c.drawRoundRect(rect,12,12,paint);
            center(c,switch(game.state) { case TITLE->"STAR DEFENDER";case PAUSED->"PAUSED";case CLEAR->"WAVE COMPLETE";case OVER->"GAME OVER";default->""; },cx,cy-53,27,CYAN);
            center(c,game.state==Game.State.OVER?game.overReason:game.state==Game.State.CLEAR?"NEXT WAVE  "+(game.level+1):"Stop the approaching invaders.",cx,cy-17,14,WHITE);
            if(game.state!=Game.State.CLEAR) {
                center(c,game.state==Game.State.PAUSED?"A / START / TAP TO RESUME":"A / START / TAP TO PLAY",cx,cy+23,14,GREEN);
                center(c,"Tap ship: fire | Drag: move + fire",cx,cy+61,14,MUTED);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action=event.getActionMasked(),index=event.getActionIndex();
            if(action==MotionEvent.ACTION_DOWN) { begin();touches.clear();getParent().requestDisallowInterceptTouchEvent(true); }
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN) {
                float x=(event.getX(index)-ox)/scale-bx,y=(event.getY(index)-oy)/scale-by;
                if(game.state==Game.State.PLAYING&&x>=0&&x<=Game.W&&y>=0&&y<=Game.H) {
                    float radius=Math.max(18,dp(20)/scale);
                    boolean self=game.playerAlive&&PlayerTouch.hits(x,y,game.playerX,Game.SHIP_Y,radius,radius);
                    touches.press(event.getPointerId(index),self);
                    if(self)game.requestShot();
                }
            } else if(action==MotionEvent.ACTION_CANCEL)touches.clear();
            else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP) {
                touches.release(event.getPointerId(index));if(action==MotionEvent.ACTION_UP)touches.clear();
            }
            screenFire=touches.firing();screenActive=false;
            int i=event.findPointerIndex(touches.movementPointer());
            if(i>=0) {
                float x=(event.getX(i)-ox)/scale-bx,y=(event.getY(i)-oy)/scale-by;
                screenActive=x>=0&&x<=Game.W&&y>=0&&y<=Game.H;
                    screenTarget=Math.max(14,Math.min(Game.W-14,x));
            }
            
            input();if(action==MotionEvent.ACTION_UP)performClick();return true;
        }
        @Override public boolean performClick() { super.performClick();return true; }
    }
}
