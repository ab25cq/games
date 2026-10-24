package com.ab25cq.games.tank;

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

public final class TankActivity extends GameActivity implements InputManager.InputDeviceListener {
    private GameView view;
    private InputManager inputs;
    private final LinkedHashSet<Integer> held=new LinkedHashSet<>();
    private int stick=Game.NONE,pad=Game.NONE,screenDirection=Game.NONE;
    private boolean touchFire,screenActive,screenFire;
    private DirectionPad dpad;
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
        TextView hint=new TextView(this);hint.setText("Tap tank: fire | Around tank / D-pad: move");hint.setTextSize(12);
        hint.setTextColor(0xffb6c9df);hint.setGravity(Gravity.CENTER);root.addView(hint,new LinearLayout.LayoutParams(-1,dp(22)));
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);row.setMotionEventSplittingEnabled(true);
        row.setPadding(dp(8),0,dp(8),dp(4));
        dpad=new DirectionPad(this);row.addView(dpad,new LinearLayout.LayoutParams(dp(104),dp(88)));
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
        held.clear();stick=pad=screenDirection=Game.NONE;touchFire=screenActive=screenFire=false;view.touches.clear();
        if(fireButton!=null)fireButton.setPressed(false);if(dpad!=null)dpad.invalidate();view.game.releaseInput();
    }
    private void pause() { view.game.pause();resetInput(); }
    private void action() { resetInput();view.game.action(); }
    private void begin() { if(view.game.state==Game.State.TITLE||view.game.state==Game.State.OVER||view.game.state==Game.State.PAUSED)action(); }
    private static int direction(int key) {
        return switch(key) {
            case KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_W -> Game.UP;
            case KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_D -> Game.RIGHT;
            case KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_S -> Game.DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_A -> Game.LEFT;
            default -> Game.NONE;
        };
    }
    private static boolean fireKey(int key) {
        return key==KeyEvent.KEYCODE_BUTTON_A||key==KeyEvent.KEYCODE_BUTTON_B||key==KeyEvent.KEYCODE_BUTTON_X||key==KeyEvent.KEYCODE_SPACE||key==KeyEvent.KEYCODE_J||key==KeyEvent.KEYCODE_F;
    }
    private void input() {
        int keys=Game.NONE;boolean fire=touchFire||screenFire;
        for(int key:held) { if(direction(key)!=Game.NONE)keys=direction(key);if(fireKey(key))fire=true; }
        view.game.move(screenActive?screenDirection:pad!=Game.NONE?pad:keys!=Game.NONE?keys:stick);view.game.shoot(fire);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if(handleMenuKey(event))return true;
        int key=event.getKeyCode();boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
        if(direction(key)!=Game.NONE||fireKey(key)) {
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
    private static int heading(float x,float y) {
        if(x==0&&y==0)return Game.NONE;
        return Math.abs(x)>Math.abs(y)?(x>0?Game.RIGHT:Game.LEFT):(y>0?Game.DOWN:Game.UP);
    }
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
    private final class DirectionPad extends View {
        final Paint p=new Paint(3);
        DirectionPad(Context context) { super(context);setContentDescription("Tank movement pad. Hold up, down, left or right to move."); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);float w=getWidth(),h=getHeight();p.setColor(0xff243b54);
            c.drawRoundRect(w*.32f,0,w*.68f,h,dp(6),dp(6),p);c.drawRoundRect(0,h*.3f,w,h*.7f,dp(6),dp(6),p);
            p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(17));
            float[] xs={w/2,w*.86f,w/2,w*.14f},ys={h*.2f,h*.57f,h*.93f,h*.57f};String[] arrows={"▲","▶","▼","◀"};
            for(int i=0;i<4;i++) { p.setColor(pad==i?0xff50dfad:0xffedf5ff);c.drawText(arrows[i],xs[i],ys[i],p); }
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int a=event.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN) { begin();getParent().requestDisallowInterceptTouchEvent(true); }
            if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)pad=Game.NONE;
            else {
                float x=event.getX()-getWidth()/2f,y=event.getY()-getHeight()/2f;
                pad=Math.hypot(x,y)<dp(8)?Game.NONE:heading(x,y);
            }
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
        static final int BG=0xff0a1323,WHITE=0xffedf5ff,MUTED=0xff8399b6,GREEN=0xff50dfad,GOLD=0xffffc45b;
        GameView(Context context) {
            super(context);setFocusableInTouchMode(true);requestFocus();prefs=getSharedPreferences("tank-guard",MODE_PRIVATE);
            game.high=prefs.getInt("high",0);savedHigh=game.high;sound=prefs.getBoolean("sound",true);
            setContentDescription("TANK GUARD. Defend your base and destroy all enemy tanks. Move with the screen or D-pad. Tap your tank or hold FIRE to shoot.");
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
            if(running) { clock+=dt;game.update(dt); }
            if(savedHigh!=game.high)save();
            if(game.soundEvent!=0) {
                if(sound&&tone!=null)tone.startTone(switch(game.soundEvent) { case 1->ToneGenerator.TONE_PROP_BEEP;case 3,5->ToneGenerator.TONE_PROP_ACK;case 4->ToneGenerator.TONE_SUP_ERROR;default->ToneGenerator.TONE_PROP_BEEP2; },game.soundEvent==1?40:110);
                game.soundEvent=0;
            }
            c.drawColor(BG);float w=getWidth(),h=getHeight();wide=w>h;
            float vw=wide?680:464,vh=wide?554:604;
            scale=Math.min(w/vw,h/vh);ox=(w-vw*scale)/2;oy=(h-vh*scale)/2;bx=24;by=wide?92:112;
            c.save();c.translate(ox,oy);c.scale(scale,scale);
            text(c,"TANK",24,36,26,GOLD);text(c,"GUARD",104,36,26,WHITE);
            text(c,"DEFEND THE LAST OUTPOST",24,57,10,MUTED);
            text(c,"SCORE "+String.format(Locale.US,"%06d",game.score),24,wide?79:84,13,WHITE);
            text(c,"STAGE "+String.format(Locale.US,"%02d",game.level),wide?230:195,wide?79:84,13,GREEN);
            text(c,"LIFE "+game.lives,wide?352:350,wide?79:84,13,GOLD);
            arena(c);
            if(wide) {
                text(c,"ENEMY LEFT",470,112,13,MUTED);text(c,String.format(Locale.US,"%02d",game.total-game.killed),470,156,38,WHITE);
                text(c,"BEST",470,196,11,MUTED);text(c,String.format(Locale.US,"%06d",game.high),470,222,23,GOLD);
                text(c,game.baseAlive?"HQ SECURE":"HQ LOST",470,267,15,game.baseAlive?GREEN:0xffff7f86);
                text(c,"SHIELD "+(int)Math.ceil(game.shield)+"s",470,310,12,GREEN);text(c,"RAPID  "+(int)Math.ceil(game.rapid)+"s",470,335,12,GOLD);
                text(c,"BRICK: BREAK",470,388,12,MUTED);text(c,"WATER: BLOCK",470,411,12,MUTED);text(c,"FOREST: HIDE",470,434,12,MUTED);
                text(c,"A / B: FIRE",470,482,13,WHITE);
            } else {
                text(c,"LEFT "+(game.total-game.killed)+" / "+game.total,24,555,13,WHITE);
                text(c,game.baseAlive?"HQ SECURE":"HQ LOST",292,555,13,GREEN);
                text(c,"BEST "+String.format(Locale.US,"%06d",game.high),24,583,12,GOLD);
                text(c,"SHIELD "+(int)Math.ceil(game.shield)+"s  STAR "+(int)Math.ceil(game.rapid)+"s",235,583,11,MUTED);
            }
            if(game.state!=Game.State.PLAYING)overlay(c);
            c.restore();
            String pauseText=switch(game.state) { case PLAYING->"PAUSE";case PAUSED->"RESUME";case CLEAR->"WAIT";default->"START"; };
            if(!pauseButton.getText().toString().equals(pauseText))pauseButton.setText(pauseText);
            String audio=sound?"SND ON":"SND OFF";if(!soundButton.getText().toString().equals(audio))soundButton.setText(audio);
            if(running)postInvalidateOnAnimation();
        }
        void arena(Canvas c) {
            c.save();c.translate(bx,by);c.clipRect(0,0,Game.SIZE,Game.SIZE);box(c,0,0,416,416,0xff17252c);
            for(int y=0;y<Game.N;y++)for(int x=0;x<Game.N;x++) {
                float xx=x*16,yy=y*16;int tile=game.tiles[y][x];
                if(tile==Game.BRICK) {
                    box(c,xx,yy,16,16,0xffa65e43);box(c,xx,yy,16,2,0xffe59b66);box(c,xx,yy+7,16,2,0xff603d35);
                    box(c,xx+7,yy,2,7,0xff603d35);box(c,xx+3,yy+9,2,7,0xff603d35);
                } else if(tile==Game.STEEL) {
                    box(c,xx,yy,16,16,0xff62798c);box(c,xx+2,yy+2,12,3,0xffc0d9e6);box(c,xx+11,yy+5,3,9,0xff334a60);
                } else if(tile==Game.WATER) {
                    box(c,xx,yy,16,16,0xff1b4f79);box(c,xx+(int)(clock*3)%4,yy+4,11,2,0xff3b88b5);box(c,xx+2,yy+11,9,2,0xff286b98);
                } else if((x+y)%2==0)box(c,xx,yy,16,16,0xff192932);
            }
            box(c,192,384,32,32,game.baseAlive?0xff33475c:0xff613b36);
            if(game.baseAlive) { box(c,198,390,20,17,GOLD);box(c,203,394,10,20,GOLD);center(c,"H",208,405,14,BG); }
            else { text(c,"X",197,409,25,0xffff7f86); }
            for(Game.Item item:game.items) {
                if(item.time<3&&((int)(clock*8)%2==0))continue;
                box(c,item.x-10,item.y-10,20,20,0xff2b6472);center(c,new String[]{"S","*","B"}[item.kind],item.x,item.y+5,15,WHITE);
            }
            for(Game.Tank e:game.enemies)tank(c,e,false);
            if(game.playerAlive)tank(c,game.player,true);
            for(Game.Bullet b:game.bullets)box(c,b.x-2,b.y-2,4,4,b.friendly?GOLD:0xffff8671);
            for(int y=0;y<Game.N;y++)for(int x=0;x<Game.N;x++)if(game.tiles[y][x]==Game.FOREST) {
                box(c,x*16,y*16,16,16,0xdd215644);box(c,x*16+2,y*16+2,8,5,0xee3b865a);box(c,x*16+6,y*16+9,8,5,0xee316e4c);
            }
            for(Game.Blast b:game.blasts) {
                paint.setColor(b.big?0xffff994f:0xffffd27b);float r=(b.big?24:9)*(1-b.time/.5f)+2;
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(b.big?5:2);c.drawCircle(b.x,b.y,r,paint);paint.setStyle(Paint.Style.FILL);
            }
            c.restore();
        }
        void tank(Canvas c,Game.Tank t,boolean player) {
            if(t.spawn>0) {
                paint.setColor(0xffcde9f5);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);
                c.drawCircle(t.x,t.y,10+(float)Math.sin(clock*15)*6,paint);paint.setStyle(Paint.Style.FILL);return;
            }
            c.save();c.translate(t.x,t.y);c.rotate(t.dir*90);
            int color=player?GOLD:t.kind==2?0xffc6a0ec:t.kind==1?0xff6dd9db:0xffff8e7d;
            box(c,-12,-12,5,24,0xff6b8493);box(c,7,-12,5,24,0xff6b8493);
            for(int i=0;i<5;i++) { int y=-11+i*5+(int)(clock*10)%3;box(c,-12,y,5,2,0xff1b2c38);box(c,7,y,5,2,0xff1b2c38); }
            box(c,-7,-10,14,21,color);box(c,-5,-6,10,11,0xff384957);box(c,-4,-5,8,8,color);box(c,-2,-20,4,17,color);
            if(t.kind==2&&!player)box(c,-4,7,8,2,t.hp>1?WHITE:0xffb05e79);
            c.restore();
            if(player&&game.shield>0) {
                paint.setColor(((int)(clock*8)%2==0)?0xff76d9ff:0xff3b83ad);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);
                c.drawCircle(t.x,t.y,18,paint);paint.setStyle(Paint.Style.FILL);
            }
        }
        void overlay(Canvas c) {
            float cx=bx+208,cy=by+208;paint.setColor(0xf00a1626);rect.set(cx-190,cy-100,cx+190,cy+100);c.drawRoundRect(rect,12,12,paint);
            center(c,switch(game.state) { case TITLE->"TANK GUARD";case PAUSED->"PAUSED";case CLEAR->"AREA SECURED";case OVER->"GAME OVER";default->""; },cx,cy-53,28,GOLD);
            center(c,game.state==Game.State.OVER?game.overReason:game.state==Game.State.CLEAR?"NEXT STAGE  "+(game.level+1):"Defend your base. Destroy every tank.",cx,cy-17,13,WHITE);
            if(game.state!=Game.State.CLEAR) {
                center(c,game.state==Game.State.PAUSED?"A / START / TAP TO RESUME":"A / START / TAP TO PLAY",cx,cy+23,14,GREEN);
                center(c,"Tap tank: fire | Around tank: move",cx,cy+61,13,MUTED);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action=event.getActionMasked(),index=event.getActionIndex();
            if(action==MotionEvent.ACTION_DOWN) { begin();touches.clear();getParent().requestDisallowInterceptTouchEvent(true); }
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN) {
                float x=(event.getX(index)-ox)/scale-bx,y=(event.getY(index)-oy)/scale-by;
                if(game.state==Game.State.PLAYING&&x>=0&&x<=Game.SIZE&&y>=0&&y<=Game.SIZE) {
                    float radius=Math.max(18,dp(20)/scale);
                    boolean self=game.playerAlive&&PlayerTouch.hits(x,y,game.player.x,game.player.y,radius,radius);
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
                screenActive=x>=0&&x<=Game.SIZE&&y>=0&&y<=Game.SIZE;
                    float dx=x-game.player.x,dy=y-game.player.y;
                    screenDirection=Math.hypot(dx,dy)<18?Game.NONE:heading(dx,dy);
            }
            if(!screenActive)screenDirection=Game.NONE;
            input();if(action==MotionEvent.ACTION_UP)performClick();return true;
        }
        @Override public boolean performClick() { super.performClick();return true; }
    }
}
