package com.ab25cq.games.blocks;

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
import java.util.LinkedHashSet;
import java.util.Locale;

public final class BlocksActivity extends GameActivity implements InputManager.InputDeviceListener {
    private GameView view;
    private InputManager inputs;
    private final LinkedHashSet<Integer> held=new LinkedHashSet<>();
    private int stick,touchDirection;
    private boolean stickDown,touchDown,hardDropUp;
    private int previousHatY;
    private Button pauseButton,soundButton;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);setVolumeControlStream(AudioManager.STREAM_MUSIC);
        inputs=(InputManager)getSystemService(INPUT_SERVICE);view=new GameView(this);setContentView(screen());
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private Button button(String text) {
        Button b=new Button(this);b.setText(text);b.setTextSize(14);b.setTextColor(0xffedf5ff);b.setFocusable(false);b.setAllCaps(false);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(2),0,dp(2),0);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff243b54));return b;
    }
    private View screen() {
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setMotionEventSplittingEnabled(true);root.setBackgroundColor(0xff0a1323);
        root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
        TextView hint=new TextView(this);hint.setText("Tap: rotate | Drag: move | Swipe up: drop");hint.setTextSize(11);hint.setGravity(Gravity.CENTER);hint.setTextColor(0xffb6c9df);
        root.addView(hint,new LinearLayout.LayoutParams(-1,dp(22)));
        LinearLayout row=new LinearLayout(this);row.setMotionEventSplittingEnabled(true);row.setPadding(dp(4),0,dp(4),0);
        View[] controls={new HoldButton(this,"◀",-1),new HoldButton(this,"▶",1),new HoldButton(this,"▼",0),button("↺"),button("↻"),button("DROP")};
        ((Button)controls[3]).setOnClickListener(v->{begin();view.game.rotate(-1);});
        ((Button)controls[4]).setOnClickListener(v->{begin();view.game.rotate(1);});
        ((Button)controls[5]).setOnClickListener(v->{begin();view.game.hardDrop();});
        for(View control:controls) {
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(54),control==controls[5]?1.4f:1);params.setMargins(dp(1),0,dp(1),0);row.addView(control,params);
        }
        root.addView(row,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout options=new LinearLayout(this);options.setPadding(dp(4),0,dp(4),dp(3));
        Button hold=button("HOLD");pauseButton=button("START");soundButton=button("SND ON");
        hold.setOnClickListener(v->{begin();view.game.hold();});pauseButton.setOnClickListener(v->action());soundButton.setOnClickListener(v->{view.sound=!view.sound;view.save();});
        for(Button b:new Button[]{hold,pauseButton,soundButton})options.addView(b,new LinearLayout.LayoutParams(0,dp(42),1));
        root.addView(options,new LinearLayout.LayoutParams(-1,-2));return root;
    }
    private void clearInput() { held.clear();stick=touchDirection=previousHatY=0;stickDown=touchDown=hardDropUp=false;view.pointer=-1;view.game.releaseInput(); }
    private void pause() { view.game.pause();clearInput(); }
    private void action() { clearInput();view.game.action(); }
    private void begin() { if(view.game.state==Game.State.TITLE||view.game.state==Game.State.OVER||view.game.state==Game.State.PAUSED)action(); }
    private static int direction(int key) {
        return switch(key) { case KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_A->-1;case KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_D->1;default->0; };
    }
    private void input() {
        int keys=0;boolean down=touchDown||stickDown;
        for(int key:held) { if(direction(key)!=0)keys=direction(key);if(key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_S)down=true; }
        view.game.move(touchDirection!=0?touchDirection:keys!=0?keys:stick);view.game.softDrop(down);
        boolean up=held.contains(KeyEvent.KEYCODE_DPAD_UP)||previousHatY<0;
        if(up&&!hardDropUp)view.game.hardDrop();hardDropUp=up;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if(handleMenuKey(event))return true;
        int key=event.getKeyCode();boolean pressed=event.getAction()==KeyEvent.ACTION_DOWN;
        if(direction(key)!=0||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_S) {
            if(pressed&&event.getRepeatCount()==0)begin();if(pressed)held.add(key);else held.remove(key);input();return true;
        }
        int command=switch(key) {
            case KeyEvent.KEYCODE_BUTTON_A,KeyEvent.KEYCODE_X -> 1;
            case KeyEvent.KEYCODE_BUTTON_B,KeyEvent.KEYCODE_Z -> 2;
            case KeyEvent.KEYCODE_W,KeyEvent.KEYCODE_SPACE -> 3;
            case KeyEvent.KEYCODE_BUTTON_X,KeyEvent.KEYCODE_BUTTON_L1,KeyEvent.KEYCODE_C,KeyEvent.KEYCODE_SHIFT_LEFT,KeyEvent.KEYCODE_SHIFT_RIGHT -> 4;
            default->0;
        };
        if(command!=0) {
            if(pressed&&event.getRepeatCount()==0) {
                if(view.game.state==Game.State.TITLE||view.game.state==Game.State.OVER||view.game.state==Game.State.PAUSED)begin();
                else if(command==1)view.game.rotate(1);else if(command==2)view.game.rotate(-1);else if(command==3)view.game.hardDrop();else view.game.hold();
            }
            return true;
        }
        if(key==KeyEvent.KEYCODE_BUTTON_START||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_P||key==KeyEvent.KEYCODE_ESCAPE) {
            if(pressed&&event.getRepeatCount()==0)action();return true;
        }
        if(key==KeyEvent.KEYCODE_BUTTON_Y||key==KeyEvent.KEYCODE_M) {
            if(pressed&&event.getRepeatCount()==0) { view.sound=!view.sound;view.save(); }return true;
        }
        return super.dispatchKeyEvent(event);
    }
    private float axis(MotionEvent e,int axis) {
        InputDevice d=e.getDevice();InputDevice.MotionRange range=d==null?null:d.getMotionRange(axis,e.getSource());float value=e.getAxisValue(axis);
        return Math.abs(value)>Math.max(.3f,range==null?0:range.getFlat())?value:0;
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if(event.isFromSource(InputDevice.SOURCE_JOYSTICK)&&event.getActionMasked()==MotionEvent.ACTION_MOVE) {
            float x=axis(event,MotionEvent.AXIS_HAT_X),hatY=axis(event,MotionEvent.AXIS_HAT_Y),y=hatY;
            if(x==0&&hatY==0) { x=axis(event,MotionEvent.AXIS_X);y=axis(event,MotionEvent.AXIS_Y); }
            stick=x>0?1:x<0?-1:0;stickDown=y>.3f;
            int vertical=hatY<0?-1:hatY>0?1:0;
            if(vertical==-1&&previousHatY!=-1)begin();
            previousHatY=vertical;input();return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
    @Override protected void onResume() { super.onResume();inputs.registerInputDeviceListener(this,null);view.running=true;view.last=0;view.invalidate(); }
    @Override protected void onPause() { pause();view.running=false;view.save();inputs.unregisterInputDeviceListener(this);super.onPause(); }
    @Override protected void onDestroy() { if(view.tone!=null)view.tone.release();super.onDestroy(); }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);if(view==null)return;
        if(!focus)pause();else if(view.getWindowInsetsController()!=null) {
            view.getWindowInsetsController().setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);view.getWindowInsetsController().hide(WindowInsets.Type.systemBars());
        }
    }
    @Override public void onInputDeviceAdded(int id) { }
    @Override public void onInputDeviceChanged(int id) { }
    @Override public void onInputDeviceRemoved(int id) { pause(); }
    private final class HoldButton extends Button {
        final int command;
        HoldButton(Context context,String text,int command) {
            super(context);this.command=command;setText(text);setTextSize(20);setTextColor(0xffedf5ff);setFocusable(false);setMinWidth(0);setMinimumWidth(0);setPadding(0,0,0,0);
            setBackgroundTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_pressed},new int[]{}},new int[]{0xff367f76,0xff243b54}));
            setContentDescription(command<0?"Move left. Hold to repeat.":command>0?"Move right. Hold to repeat.":"Soft drop. Hold to fall faster.");
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action=event.getActionMasked();if(action==MotionEvent.ACTION_DOWN) { begin();getParent().requestDisallowInterceptTouchEvent(true); }
            boolean pressed=false;
            if(action!=MotionEvent.ACTION_UP&&action!=MotionEvent.ACTION_CANCEL)for(int i=0;i<event.getPointerCount();i++) {
                if(action==MotionEvent.ACTION_POINTER_UP&&i==event.getActionIndex())continue;
                if(event.getX(i)>=0&&event.getX(i)<getWidth()&&event.getY(i)>=0&&event.getY(i)<getHeight())pressed=true;
            }
            if(command==0)touchDown=pressed;
            else if(pressed)touchDirection=command;
            else if(touchDirection==command)touchDirection=0;
            setPressed(pressed);input();if(action==MotionEvent.ACTION_UP)performClick();return true;
        }
        @Override public boolean performClick() { super.performClick();return true; }
    }
    private final class GameView extends View {
        final Game game=new Game();final Paint paint=new Paint();final RectF rect=new RectF();final SharedPreferences prefs;
        final int[] colors={0xff76e8e3,0xffffd66c,0xffc6a0ec,0xff739eff,0xffffad71,0xff50dfad,0xffff7f99};
        ToneGenerator tone;boolean running,sound;long last;int savedHigh,pointer=-1;float scale=1,ox,oy,bx,by,lastX,lastY,downX,downY;boolean dragged;
        static final int BG=0xff080f22,WHITE=0xffedf5ff,MUTED=0xff8399b6,CYAN=0xff76e8e3,GOLD=0xffffc45b;
        GameView(Context context) {
            super(context);setFocusableInTouchMode(true);requestFocus();prefs=getSharedPreferences("block-drop",MODE_PRIVATE);
            game.high=prefs.getInt("high",0);savedHigh=game.high;sound=prefs.getBoolean("sound",true);
            setContentDescription("BLOCK DROP. Fill horizontal lines to clear them. Tap to rotate, drag to move, or swipe up to hard drop.");
            try { tone=new ToneGenerator(AudioManager.STREAM_MUSIC,35); }catch(RuntimeException ignored) { }
        }
        void save() { prefs.edit().putInt("high",game.high).putBoolean("sound",sound).apply();savedHigh=game.high; }
        void box(Canvas c,float x,float y,float w,float h,int color) { paint.setStyle(Paint.Style.FILL);paint.setColor(color);c.drawRect(x,y,x+w,y+h,paint); }
        void text(Canvas c,String s,float x,float y,float size,int color) {
            paint.setAntiAlias(true);paint.setColor(color);paint.setTextSize(size);paint.setTypeface(Typeface.MONOSPACE);paint.setStyle(Paint.Style.FILL);c.drawText(s,x,y,paint);paint.setAntiAlias(false);
        }
        void center(Canvas c,String s,float x,float y,float size,int color) { paint.setTypeface(Typeface.MONOSPACE);paint.setTextSize(size);text(c,s,x-paint.measureText(s)/2,y,size,color); }
        void tile(Canvas c,float x,float y,float size,int color,boolean ghost) {
            if(ghost) {
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f);paint.setColor(color);c.drawRect(x+2,y+2,x+size-2,y+size-2,paint);paint.setStyle(Paint.Style.FILL);
            } else { box(c,x+1,y+1,size-2,size-2,color);box(c,x+3,y+3,size-6,2,0x66ffffff);box(c,x+size-4,y+4,2,size-7,0x33000000); }
        }
        void miniature(Canvas c,int type,float x,float y) {
            if(type<0)return;
            for(int i=0;i<4;i++)tile(c,x+Game.cellX(type,0,i)*17,y+Game.cellY(type,0,i)*17,17,colors[type],false);
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);long now=System.nanoTime();float dt=last==0?0:Math.min(.05f,(now-last)/1e9f);last=now;
            if(running)game.update(dt);if(savedHigh!=game.high)save();
            if(game.soundEvent!=0) {
                if(sound&&tone!=null)tone.startTone(switch(game.soundEvent) { case 3,5->ToneGenerator.TONE_PROP_ACK;case 4->ToneGenerator.TONE_SUP_ERROR;case 2->ToneGenerator.TONE_PROP_BEEP2;default->ToneGenerator.TONE_PROP_BEEP; },game.soundEvent==1?25:110);
                game.soundEvent=0;
            }
            c.drawColor(BG);float width=getWidth(),height=getHeight();boolean wide=width>height;
            float vw=wide?700:464,vh=594;bx=wide?176:20;by=79;
            scale=Math.min(width/vw,height/vh);ox=(width-vw*scale)/2;oy=(height-vh*scale)/2;
            c.save();c.translate(ox,oy);c.scale(scale,scale);
            text(c,"BLOCK",20,32,26,CYAN);text(c,"DROP",116,32,26,WHITE);text(c,"FIND YOUR NEXT LINE",20,55,11,MUTED);
            box(c,bx-2,by-2,244,484,0xff294258);box(c,bx,by,240,480,0xff101d32);
            for(int row=0;row<20;row++)for(int col=0;col<10;col++) {
                if((row+col)%2==0)box(c,bx+col*24,by+row*24,24,24,0xff132238);
                int v=game.board[row+Game.HIDDEN][col];
                if(v!=0)tile(c,bx+col*24,by+row*24,24,game.clearing[row+Game.HIDDEN]?WHITE:colors[v-1],false);
            }
            if(game.state==Game.State.PLAYING||game.state==Game.State.PAUSED) {
                drawPiece(c,game.ghostY(),true);drawPiece(c,game.y,false);
            }
            float sx=bx+265;
            text(c,"SCORE",sx,96,11,MUTED);text(c,String.format(Locale.US,"%06d",game.score),sx,123,24,WHITE);
            text(c,"BEST",sx,153,11,MUTED);text(c,String.format(Locale.US,"%06d",game.high),sx,177,18,GOLD);
            text(c,"LEVEL "+game.level,sx,212,15,CYAN);text(c,"LINES "+game.lines,sx,238,15,WHITE);
            text(c,"NEXT",sx,275,12,MUTED);int[] next=game.preview();
            for(int i=0;i<next.length;i++)miniature(c,next[i],sx,284+i*48);
            text(c,"HOLD",wide?36:sx,wide?111:466,12,game.canHold?CYAN:MUTED);
            miniature(c,game.held,wide?36:sx,wide?125:477);
            if(wide) { text(c,"A: ROTATE",24,245,12,WHITE);text(c,"B: REVERSE",24,271,12,MUTED);text(c,"UP: DROP",24,297,12,MUTED);text(c,"X: HOLD",24,323,12,MUTED); }
            if(game.combo>0)text(c,"COMBO "+game.combo,sx,554,13,GOLD);
            text(c,"GHOST = LANDING POSITION",bx,581,10,MUTED);
            if(game.state==Game.State.TITLE||game.state==Game.State.PAUSED||game.state==Game.State.OVER)overlay(c,vw);
            c.restore();
            String state=switch(game.state) { case PLAYING->"PAUSE";case PAUSED->"RESUME";case CLEAR->"CLEARING";default->"START"; };
            if(!pauseButton.getText().toString().equals(state))pauseButton.setText(state);
            String audio=sound?"SND ON":"SND OFF";if(!soundButton.getText().toString().equals(audio))soundButton.setText(audio);
            if(running)postInvalidateOnAnimation();
        }
        void drawPiece(Canvas c,int row,boolean ghost) {
            for(int i=0;i<4;i++) {
                int x=game.x+Game.cellX(game.piece,game.rotation,i),y=row+Game.cellY(game.piece,game.rotation,i)-Game.HIDDEN;
                if(y>=0&&y<20)tile(c,bx+x*24,by+y*24,24,colors[game.piece],ghost);
            }
        }
        void overlay(Canvas c,float width) {
            float cx=width/2,cy=306;paint.setColor(0xf0081326);rect.set(cx-200,cy-98,cx+200,cy+98);c.drawRoundRect(rect,12,12,paint);
            center(c,game.state==Game.State.TITLE?"BLOCK DROP":game.state==Game.State.PAUSED?"PAUSED":"GAME OVER",cx,cy-48,29,CYAN);
            center(c,game.state==Game.State.OVER?"SCORE "+game.score+" / LINES "+game.lines:"Fill horizontal lines to clear them.",cx,cy-10,14,WHITE);
            center(c,game.state==Game.State.PAUSED?"A / START / TAP TO RESUME":"A / START / TAP TO PLAY",cx,cy+31,14,GOLD);
            center(c,"Tap: rotate | Swipe up: hard drop",cx,cy+67,13,MUTED);
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN) {
                begin();pointer=event.getPointerId(0);downX=lastX=event.getX();downY=lastY=event.getY();dragged=false;
                getParent().requestDisallowInterceptTouchEvent(true);
            } else if(action==MotionEvent.ACTION_MOVE) {
                int i=event.findPointerIndex(pointer);
                if(i>=0) {
                    float x=event.getX(i),y=event.getY(i),step=Math.max(dp(14),24*scale);
                    while(Math.abs(x-lastX)>=step) { int direction=x>lastX?1:-1;game.shift(direction);lastX+=direction*step;dragged=true; }
                    while(y-lastY>=step) { game.softStep();lastY+=step;dragged=true; }
                    if(Math.abs(y-downY)>step)dragged=true;
                }
            } else if(action==MotionEvent.ACTION_UP) {
                float dx=event.getX()-downX,dy=event.getY()-downY;
                if(pointer>=0) {
                    if(dy<-Math.max(dp(48),48*scale)&&Math.abs(dy)>Math.abs(dx))game.hardDrop();
                    else if(!dragged&&Math.hypot(dx,dy)<dp(18))game.rotate(1);
                }
                pointer=-1;performClick();
            } else if(action==MotionEvent.ACTION_CANCEL||(action==MotionEvent.ACTION_POINTER_UP&&event.getPointerId(event.getActionIndex())==pointer))pointer=-1;
            return true;
        }
        @Override public boolean performClick() { super.performClick();return true; }
    }
}
