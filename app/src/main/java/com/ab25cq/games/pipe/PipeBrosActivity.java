package com.ab25cq.games.pipe;

import com.ab25cq.games.GameActivity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.hardware.input.InputManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.window.OnBackInvokedDispatcher;
import java.util.HashSet;
import java.util.Locale;

public final class PipeBrosActivity extends GameActivity implements InputManager.InputDeviceListener {
    private GameView view;
    private InputManager inputs;
    private final HashSet<Integer> held=new HashSet<>();
    private float stick;
    private final CharacterTouch characterTouch=new CharacterTouch();
    private boolean touchLeft,touchRight;
    private Button leftButton,rightButton,jumpButton,pauseButton,soundButton;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        view=new GameView(this); setContentView(touchScreen());
        view.setOnApplyWindowInsetsListener((v,insets)-> {
            Insets safe=insets.getInsets(WindowInsets.Type.displayCutout()|WindowInsets.Type.systemBars());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom); return insets;
        });
        inputs=(InputManager)getSystemService(INPUT_SERVICE);
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(!focus&&view!=null) pause();
        if(focus&&view!=null&&view.getWindowInsetsController()!=null) {
            view.getWindowInsetsController().setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            view.getWindowInsetsController().hide(WindowInsets.Type.systemBars());
        }
    }
    @Override protected void onResume() {
        super.onResume(); inputs.registerInputDeviceListener(this,null);
        view.running=true; view.last=0; view.invalidate(); controllerName();
    }
    @Override protected void onPause() {
        pause(); view.running=false; view.save(); inputs.unregisterInputDeviceListener(this); super.onPause();
    }
    @Override protected void onDestroy() { view.release(); super.onDestroy(); }
    private void clear() {
        characterTouch.clear();
        touchLeft=touchRight=false;
        if(leftButton!=null) { leftButton.setPressed(false); rightButton.setPressed(false); jumpButton.setPressed(false); }
        held.clear(); stick=0; view.touchMove=0; view.touchJump=false; view.game.releaseInput(); }
    private void pause() { view.game.pause(); clear(); }
    private void action() { clear(); view.game.action(); }
    private int dp(int size) { return Math.round(size*getResources().getDisplayMetrics().density); }
    private View touchScreen() {
        LinearLayout screen=new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL); screen.setMotionEventSplittingEnabled(true);
        screen.setBackgroundColor(0xff0a1323);
        screen.addView(view,new LinearLayout.LayoutParams(-1,0,1));
        TextView hint=new TextView(this);
        hint.setText("Sides: move | Diagonal: jump | Above: jump up");
        hint.setTextSize(12); hint.setTextColor(0xffb8cbe2); hint.setGravity(Gravity.CENTER);
        hint.setPadding(0,dp(3),0,dp(3));
        screen.addView(hint,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout controls=new LinearLayout(this);
        controls.setMotionEventSplittingEnabled(true); controls.setPadding(dp(4),0,dp(4),dp(4));
        leftButton=touchButton("◀","Move left"); rightButton=touchButton("▶","Move right");
        pauseButton=touchButton("START","Start, pause or resume"); soundButton=touchButton("SND ON","Toggle sound effects");
        jumpButton=touchButton("JUMP","Jump. Hold to jump higher.");
        Button[] buttons={leftButton,rightButton,pauseButton,soundButton,jumpButton};
        for(Button button:buttons) {
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(64),button==jumpButton?1.6f:1);
            params.setMargins(dp(2),0,dp(2),0); controls.addView(button,params);
        }
        bindTouch(leftButton,0); bindTouch(rightButton,1); bindTouch(jumpButton,2);
        pauseButton.setOnClickListener(v->action()); soundButton.setOnClickListener(v->view.toggleSound());
        screen.addView(controls,new LinearLayout.LayoutParams(-1,-2));
        return screen;
    }
    private Button touchButton(String text,String description) {
        Button button=new Button(this); button.setText(text); button.setTextSize(14);
        button.setTextColor(0xffe8f1ff); button.setContentDescription(description);
        button.setMinWidth(0); button.setMinimumWidth(0); button.setPadding(dp(2),0,dp(2),0);
        button.setFocusable(false); button.setAllCaps(false);
        android.content.res.ColorStateList colors=new android.content.res.ColorStateList(
            new int[][]{new int[]{android.R.attr.state_pressed},new int[]{}},new int[]{0xff367f76,0xff243b54});
        button.setBackgroundTintList(colors);
        return button;
    }
    private void bindTouch(Button button,int control) {
        button.setOnTouchListener((v,event)-> {
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN) {
                if(view.game.state==Game.State.TITLE||view.game.state==Game.State.OVER||view.game.state==Game.State.PAUSED) action();
                v.getParent().requestDisallowInterceptTouchEvent(true);
            }
            boolean pressed=false;
            if(action!=MotionEvent.ACTION_UP&&action!=MotionEvent.ACTION_CANCEL) {
                for(int i=0;i<event.getPointerCount();i++) {
                    if(action==MotionEvent.ACTION_POINTER_UP&&i==event.getActionIndex())continue;
                    float x=event.getX(i),y=event.getY(i);
                    if(x>=0&&x<v.getWidth()&&y>=0&&y<v.getHeight())pressed=true;
                }
            }
            if(control==0)touchLeft=pressed;
            else if(control==1)touchRight=pressed;
            else view.touchJump=pressed;
            view.touchMove=(touchRight?1:0)-(touchLeft?1:0);
            v.setPressed(pressed); input();
            if(action==MotionEvent.ACTION_UP)v.performClick();
            return true;
        });
    }
    private void updateTouchButtons() {
        String label=switch(view.game.state) {
            case PLAYING -> "PAUSE"; case PAUSED -> "RESUME";
            case TITLE,OVER -> "START"; default -> "WAIT";
        };
        if(!pauseButton.getText().toString().equals(label))pauseButton.setText(label);
        String audio=view.sound?"SND ON":"SND OFF";
        if(!soundButton.getText().toString().equals(audio))soundButton.setText(audio);
    }
    private void controllerName() {
        view.controller="TOUCH / KEYBOARD READY";
        for(int id:InputDevice.getDeviceIds()) {
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null&&(d.supportsSource(InputDevice.SOURCE_GAMEPAD)||d.supportsSource(InputDevice.SOURCE_JOYSTICK))) {
                view.controller="PAD CONNECTED / "+d.getName(); return;
            }
        }
    }
    @Override public void onInputDeviceAdded(int id) { controllerName(); }
    @Override public void onInputDeviceChanged(int id) { controllerName(); }
    @Override public void onInputDeviceRemoved(int id) { pause(); controllerName(); }
    private void input() {
        float keys=(held.contains(KeyEvent.KEYCODE_DPAD_RIGHT)||held.contains(KeyEvent.KEYCODE_D)?1:0)-(held.contains(KeyEvent.KEYCODE_DPAD_LEFT)||held.contains(KeyEvent.KEYCODE_A)?1:0);
        view.game.move(characterTouch.active()?characterTouch.movement():view.touchMove!=0?view.touchMove:keys!=0?keys:stick);
        boolean jump=view.touchJump||characterTouch.jump();
        for(int code:held) if(isJump(code)) jump=true;
        view.game.jump(jump);
    }
    private static boolean isJump(int key) {
        return key==KeyEvent.KEYCODE_BUTTON_A||key==KeyEvent.KEYCODE_BUTTON_B||key==KeyEvent.KEYCODE_SPACE||key==KeyEvent.KEYCODE_W||key==KeyEvent.KEYCODE_DPAD_UP;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (handleMenuKey(e)) return true;
        int k=e.getKeyCode(); boolean down=e.getAction()==KeyEvent.ACTION_DOWN;
        if(k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT||k==KeyEvent.KEYCODE_A||k==KeyEvent.KEYCODE_D||isJump(k)) {
            if(down&&e.getRepeatCount()==0&&isJump(k)&&(view.game.state==Game.State.TITLE||view.game.state==Game.State.OVER||view.game.state==Game.State.PAUSED)) action();
            else { if(down)held.add(k);else held.remove(k); input(); }
            return true;
        }
        if(k==KeyEvent.KEYCODE_BUTTON_START||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_P||k==KeyEvent.KEYCODE_ESCAPE||k==KeyEvent.KEYCODE_BUTTON_SELECT) {
            if(down&&e.getRepeatCount()==0) action(); return true;
        }
        if(k==KeyEvent.KEYCODE_BUTTON_Y||k==KeyEvent.KEYCODE_M) {
            if(down&&e.getRepeatCount()==0) view.toggleSound(); return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private float axis(MotionEvent e,int axis) {
        InputDevice d=e.getDevice(); InputDevice.MotionRange range=d==null?null:d.getMotionRange(axis,e.getSource());
        float v=e.getAxisValue(axis),flat=Math.min(.95f,Math.max(.22f,range==null?0:range.getFlat()));
        return Math.abs(v)<=flat?0:Math.signum(v)*(Math.abs(v)-flat)/(1-flat);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if(e.isFromSource(InputDevice.SOURCE_JOYSTICK)&&e.getActionMasked()==MotionEvent.ACTION_MOVE) {
            float hat=axis(e,MotionEvent.AXIS_HAT_X); stick=hat!=0?hat:axis(e,MotionEvent.AXIS_X); input(); return true;
        }
        return super.dispatchGenericMotionEvent(e);
    }
    private final class GameView extends View {
        final Game game=new Game();
        final Paint paint=new Paint();
        final RectF rect=new RectF();
        final SharedPreferences prefs;
        ToneGenerator tone;
        boolean running,sound,touchJump;
        float touchMove,scale=1,ox,oy,bx,by,vw,vh,clock;
        long last;
        int savedHigh;
        String controller="";
        static final int BG=0xff0a1323,WHITE=0xffe8f1ff,MUTED=0xff8399b6,GOLD=0xffffc45b,GREEN=0xff50dfad;
        GameView(Context context) {
            super(context); setFocusableInTouchMode(true); requestFocus();
            prefs=context.getSharedPreferences("pipe-bros",MODE_PRIVATE);
            game.high=prefs.getInt("high",0); savedHigh=game.high; sound=prefs.getBoolean("sound",true);
            setContentDescription("PIPE BROS. Move left or right. Jump to bump enemies from below, then kick them. A or B jumps. START pauses. Touch either side of the character to move. Touch diagonally above to jump sideways; directly above to jump straight up.");
            try { tone=new ToneGenerator(AudioManager.STREAM_MUSIC,40); } catch(RuntimeException ignored) { }
        }
        void save() { prefs.edit().putInt("high",game.high).putBoolean("sound",sound).apply(); savedHigh=game.high; }
        void toggleSound() { sound=!sound; save(); }
        void release() { if(tone!=null) { tone.release(); tone=null; } }
        void box(Canvas c,float x,float y,float w,float h,int color) {
            paint.setColor(color); paint.setStyle(Paint.Style.FILL); c.drawRect(x,y,x+w,y+h,paint);
        }
        void round(Canvas c,float x,float y,float w,float h,float r,int color) {
            rect.set(x,y,x+w,y+h); paint.setColor(color); paint.setStyle(Paint.Style.FILL); c.drawRoundRect(rect,r,r,paint);
        }
        void text(Canvas c,String s,float x,float y,float size,int color) {
            paint.setAntiAlias(true); paint.setColor(color); paint.setTextSize(size); paint.setTypeface(Typeface.MONOSPACE); c.drawText(s,x,y,paint); paint.setAntiAlias(false);
        }
        void center(Canvas c,String s,float x,float y,float size,int color) {
            paint.setTextSize(size); paint.setTypeface(Typeface.MONOSPACE); text(c,s,x-paint.measureText(s)/2,y,size,color);
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            long now=System.nanoTime(); float dt=last==0?0:Math.min(.05f,(now-last)/1e9f); last=now;
            if(running) { clock+=dt; game.update(dt); }
            if(savedHigh!=game.high) save();
            if(game.soundEvent!=0) {
                if(sound&&tone!=null) {
                    int type=switch(game.soundEvent) { case 1 -> ToneGenerator.TONE_PROP_BEEP; case 2 -> ToneGenerator.TONE_PROP_BEEP2; case 3,5 -> ToneGenerator.TONE_PROP_ACK; default -> ToneGenerator.TONE_SUP_ERROR; };
                    tone.startTone(type,game.soundEvent==1?55:130);
                }
                game.soundEvent=0;
            }
            c.drawColor(BG);
            float w=getWidth()-getPaddingLeft()-getPaddingRight(),h=getHeight()-getPaddingTop()-getPaddingBottom();
            boolean landscape=w>h; vw=landscape?800:680; vh=landscape?600:660;
            scale=Math.min(w/vw,h/vh); ox=getPaddingLeft()+(w-vw*scale)/2; oy=getPaddingTop()+(h-vh*scale)/2;
            bx=(vw-640)/2; by=landscape?78:125;
            c.save(); c.translate(ox,oy); c.scale(scale,scale);
            text(c,"PIPE",bx,36,27,GREEN); text(c,"BROS",bx+81,36,27,WHITE);
            text(c,"BUMP. FLIP. KICK.",bx+180,33,11,MUTED);
            text(c,"BEST "+String.format(Locale.US,"%06d",game.high),bx+450,33,13,GOLD);
            text(c,"SCORE "+String.format(Locale.US,"%06d",game.score),bx,by-15,14,WHITE);
            center(c,"PHASE "+String.format(Locale.US,"%02d",game.level),vw/2,by-15,14,GREEN);
            text(c,"LIFE "+game.lives+"   KO "+game.killed+"/"+game.total,bx+465,by-15,13,WHITE);
            if(!landscape) text(c,"A SMALL NIGHT SHIFT AT THE PIPEWORKS",bx,83,11,MUTED);
            drawArena(c);
            text(c,"TOUCH: SIDES = MOVE / ABOVE = JUMP",bx,vh-17,11,MUTED);
            if(characterTouch.active()) {
                float tx=bx+characterTouch.x(),ty=by+characterTouch.y();
                paint.setColor(characterTouch.jump()?GREEN:GOLD); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2);
                c.drawCircle(tx,ty,14,paint); paint.setStyle(Paint.Style.FILL);
                center(c,characterTouch.jump()?"JUMP":characterTouch.movement()<0?"LEFT":characterTouch.movement()>0?"RIGHT":"STOP",tx,ty-21,12,GREEN);
            }
            updateTouchButtons();
            if(game.state!=Game.State.PLAYING) overlay(c);
            c.restore(); if(running) postInvalidateOnAnimation();
        }
        void drawArena(Canvas c) {
            c.save(); c.translate(bx,by); c.clipRect(0,0,640,480);
            box(c,0,0,640,480,0xff111f34);
            for(int row=0;row<15;row++) for(int col=-1;col<11;col++) box(c,col*64+(row%2)*32+1,row*32+1,62,30,0xff15263b);
            for(int i=0;i<3;i++) {
                box(c,150+i*170,23,36,4,0xff374a60); box(c,156+i*170,27,24,3,0xfff8d59a);
                paint.setShader(new LinearGradient(0,30,0,130,0x12ffdc96,0x00ffdc96,Shader.TileMode.CLAMP));
                c.drawRect(140+i*170,31,196+i*170,130,paint); paint.setShader(null);
            }
            pipe(c,0,112,false); pipe(c,576,112,true); pipe(c,0,408,false); pipe(c,576,408,true);
            for(Game.Platform p:game.platforms) {
                float yy=p.y-(float)Math.sin(p.bump/.3f*Math.PI)*5;
                box(c,p.x,yy,p.w,12,0xffcf794b); box(c,p.x,yy,p.w,3,0xffffc581);
                for(float xx=p.x;xx<p.x+p.w;xx+=24) box(c,xx,yy+5,2,7,0xff754536);
                box(c,p.x,yy+12,p.w,3,0xff081421);
            }
            if(game.pow>0) {
                box(c,295,400,50,24,0xff285a9e); box(c,295,400,50,3,0xff8accff);
                center(c,"POW",320,416,15,WHITE);
                for(int i=0;i<game.pow;i++) box(c,303+i*12,420,9,2,GOLD);
            }
            box(c,0,460,640,20,0xff91523a); box(c,0,460,640,4,0xffffbd7c);
            for(int i=0;i<27;i++) box(c,i*25,467,2,13,0xff482e2b);
            for(Game.Enemy e:game.enemies) { enemy(c,e,e.x); if(e.x<0)enemy(c,e,e.x+640); if(e.x>614)enemy(c,e,e.x-640); }
            if(game.level>=2&&game.fireX>=-30) {
                float fy=game.fireY+(float)Math.sin(game.elapsed*3)*20;
                paint.setColor(0x44ff784f); c.drawCircle(game.fireX,fy,16,paint);
                paint.setColor(0xffff8c42); c.drawCircle(game.fireX,fy,9,paint);
                paint.setColor(GOLD); c.drawCircle(game.fireX+2,fy-2,5,paint);
            }
            if(game.state!=Game.State.OVER&&(game.invincible<=0||((int)(clock*12)%2==0)||game.state==Game.State.TITLE)) {
                player(c,game.x,game.y); if(game.x<0)player(c,game.x+640,game.y); if(game.x>618)player(c,game.x-640,game.y);
            }
            for(Game.Spark s:game.sparks) box(c,s.x,s.y,4,4,s.color);
            c.restore(); box(c,bx,by+480,640,2,0xff2d4560);
        }
        void pipe(Canvas c,float x,float y,boolean right) {
            box(c,x,y,64,34,0xff247a68); box(c,x+5,y+3,54,7,0xff40c69b); box(c,x+8,y+13,48,17,0xff1d5d55);
            box(c,right?x:x+52,y-4,12,42,0xff3cbb92); box(c,right?x+3:x+55,y-4,3,42,0xff8ce9b6);
        }
        void player(Canvas c,float x,float y) {
            c.save(); c.translate(Math.round(x),Math.round(y));
            int walk=game.grounded&&Math.abs(game.vx)>15?(int)(clock*14)%2:0;
            box(c,4,0,15,5,GOLD); box(c,1,5,22,4,GOLD); box(c,5,9,14,10,0xffffcea5); box(c,4,9,5,7,0xff694339);
            box(c,game.vx<0?10:16,11,2,3,BG); box(c,2,19,20,6,GOLD); box(c,6,18,11,10,0xff608df0);
            box(c,6,18,3,5,0xff91b9ff); box(c,15,18,3,5,0xff91b9ff);
            box(c,3-walk*2,27,9,3,0xffdceaff); box(c,14+walk*2,27,9,3,0xffdceaff); c.restore();
        }
        void enemy(Canvas c,Game.Enemy e,float x) {
            c.save(); c.translate(Math.round(x+13),Math.round(e.y+11)); if(e.flipped>0) c.scale(1,-1);
            int color=e.kind==0?GREEN:0xffff7f86;
            box(c,-10,-10,20,5,color); box(c,-13,-5,26,15,color); box(c,-9,-6,18,10,e.kind==0?0xff277e73:0xffa74466);
            box(c,-9,-5,5,5,WHITE); box(c,4,-5,5,5,WHITE); box(c,-7,-4,2,3,BG); box(c,5,-4,2,3,BG);
            int walk=(int)(clock*10)%2*2; box(c,-13+walk,10,9,3,color); box(c,4-walk,10,9,3,color); c.restore();
            if(e.flipped>0) center(c,e.flipped<2?"!!":"*",x+13,e.y-8,13,GOLD);
        }
        void overlay(Canvas c) {
            float cx=bx+320,cy=by+239; round(c,bx+57,cy-109,526,218,12,0xf2091526);
            String title=switch(game.state) { case TITLE -> "PIPE BROS"; case PAUSED -> "PAUSED"; case DYING -> "OUCH!"; case CLEAR -> "SHIFT COMPLETE!"; case OVER -> "GAME OVER"; default -> ""; };
            center(c,title,cx,cy-58,34,GOLD);
            String line=switch(game.state) {
                case TITLE -> "Bump from below. Kick when flipped."; case PAUSED -> "Your shift is waiting."; case DYING -> "LIVES LEFT  "+game.lives;
                case CLEAR -> "PHASE BONUS  +"+(1000*game.level); case OVER -> "SCORE "+game.score+"   BEST "+game.high; default -> "";
            };
            center(c,line,cx,cy-20,15,WHITE);
            if(game.state==Game.State.TITLE||game.state==Game.State.OVER||game.state==Game.State.PAUSED) {
                round(c,cx-173,cy+7,346,42,8,0xff25404e);
                center(c,game.state==Game.State.PAUSED?"A / START / TAP TO RESUME":"A / START / TAP TO PLAY",cx,cy+34,16,GREEN);
                center(c,"Sides: move | Diagonal: jump | Above: jump up",cx,cy+78,12,MUTED);
            }
        }
        private float touchX(MotionEvent event,int index) { return (event.getX(index)-ox)/scale-bx; }
        private float touchY(MotionEvent event,int index) { return (event.getY(index)-oy)/scale-by; }
        private float playerCenter(float touchX) {
            float center=game.x+Game.PW/2;
            // A partially wrapped player is visible at both edges.
            if(game.x<0&&Math.abs(touchX-(center+Game.W))<Math.abs(touchX-center))center+=Game.W;
            else if(game.x>Game.W-Game.PW&&Math.abs(touchX-(center-Game.W))<Math.abs(touchX-center))center-=Game.W;
            return center;
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action=event.getActionMasked(),index=event.getActionIndex();
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN) {
                if(game.state==Game.State.TITLE||game.state==Game.State.OVER||game.state==Game.State.PAUSED)PipeBrosActivity.this.action();
                float x=touchX(event,index),y=touchY(event,index);
                if(game.state==Game.State.PLAYING&&x>=0&&x<=Game.W&&y>=0&&y<=Game.H) {
                    characterTouch.press(event.getPointerId(index),x,y,playerCenter(x),game.y+Game.PH/2);
                    if(characterTouch.jump()&&characterTouch.movement()==0)game.vx=0;
                }
                getParent().requestDisallowInterceptTouchEvent(true);
            } else if(action==MotionEvent.ACTION_MOVE) {
                float slop=ViewConfiguration.get(getContext()).getScaledTouchSlop()/scale;
                for(int i=0;i<event.getPointerCount();i++) {
                    float x=touchX(event,i),y=touchY(event,i);
                    if(x<0||x>Game.W||y<0||y>Game.H)characterTouch.release(event.getPointerId(i));
                    else characterTouch.drag(event.getPointerId(i),x,y,playerCenter(x),game.y+Game.PH/2,slop);
                }
            } else if(action==MotionEvent.ACTION_POINTER_UP||action==MotionEvent.ACTION_UP) {
                characterTouch.release(event.getPointerId(index));
                if(action==MotionEvent.ACTION_UP) { characterTouch.clear(); performClick(); }
            } else if(action==MotionEvent.ACTION_CANCEL)characterTouch.clear();
            input(); return true;
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
