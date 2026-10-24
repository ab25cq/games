package com.ab25cq.pacmaze;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.hardware.input.InputManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.view.*;
import android.window.OnBackInvokedDispatcher;

public class MainActivity extends Activity implements InputManager.InputDeviceListener {
    private GameView view;
    private InputManager inputs;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view=new GameView(this); setContentView(view);
        view.setOnApplyWindowInsetsListener((v,insets)-> {
            Insets safe=insets.getInsets(WindowInsets.Type.displayCutout()|WindowInsets.Type.systemBars());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom); return insets;
        });
        inputs=(InputManager)getSystemService(INPUT_SERVICE);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,()->view.game.pause());
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus&&view!=null) {
            WindowInsetsController controller=view.getWindowInsetsController();
            if(controller!=null) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            }
        }
    }
    @Override protected void onResume() { super.onResume(); inputs.registerInputDeviceListener(this,null); view.running=true; view.last=0; view.invalidate(); view.controller=controllerName(); }
    @Override protected void onPause() { view.running=false; view.game.pause(); view.save(); inputs.unregisterInputDeviceListener(this); super.onPause(); }
    @Override protected void onDestroy() { view.release(); super.onDestroy(); }
    private String controllerName() {
        for(int id:InputDevice.getDeviceIds()) {
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null&&((d.getSources()&InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD||(d.getSources()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK)) return d.getName();
        }
        return "No controller · touch / keyboard ready";
    }
    @Override public void onInputDeviceAdded(int id) { view.controller=controllerName(); }
    @Override public void onInputDeviceChanged(int id) { view.controller=controllerName(); }
    @Override public void onInputDeviceRemoved(int id) { view.game.pause(); view.controller=controllerName(); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int d=switch(e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_D -> Game.RIGHT;
            case KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_S -> Game.DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_A -> Game.LEFT;
            case KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_W -> Game.UP;
            default -> Game.NONE;
        };
        if(d>=0) { if(e.getAction()==KeyEvent.ACTION_DOWN) view.game.direction(d); return true; }
        switch(e.getKeyCode()) {
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_SPACE:
                if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0) view.game.action(); return true;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE:
                if(e.getAction()==KeyEvent.ACTION_DOWN) view.game.pause(); return true;
            case KeyEvent.KEYCODE_BUTTON_Y: case KeyEvent.KEYCODE_M:
                if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0) view.toggleSound(); return true;
            default: return super.dispatchKeyEvent(e);
        }
    }
    private float axis(MotionEvent e,int axis) {
        InputDevice device=e.getDevice();
        InputDevice.MotionRange range=device==null?null:device.getMotionRange(axis,e.getSource());
        float value=e.getAxisValue(axis);
        return Math.abs(value)>Math.max(0.22f,range==null?0:range.getFlat())?value:0;
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if((e.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK&&e.getActionMasked()==MotionEvent.ACTION_MOVE) {
            float x=axis(e,MotionEvent.AXIS_HAT_X),y=axis(e,MotionEvent.AXIS_HAT_Y);
            if(x==0&&y==0) { x=axis(e,MotionEvent.AXIS_X); y=axis(e,MotionEvent.AXIS_Y); }
            if(x!=0||y!=0) view.game.direction(Math.abs(x)>Math.abs(y)?(x>0?Game.RIGHT:Game.LEFT):(y>0?Game.DOWN:Game.UP));
            return true;
        }
        return super.dispatchGenericMotionEvent(e);
    }

    private static final class GameView extends View {
        final Game game=new Game();
        final Paint paint=new Paint(3);
        final RectF rect=new RectF();
        final Path path=new Path();
        final SharedPreferences prefs;
        ToneGenerator tone;
        boolean running, sound;
        long last;
        float clock,scale=1,offsetX,offsetY,boardX,boardY;
        float downX,downY;
        boolean landscape,swiped;
        String controller="";
        int savedHigh;
        static final int BG=0xff080d1c,WHITE=0xffedf5ff,MUTED=0xff8393b3,YELLOW=0xffffdf57,CYAN=0xff50e5e0;
        static final int[] COLORS={0xffff657a,0xffffa5d5,0xff50e5e0,0xffffb366};
        GameView(Context c) {
            super(c); setFocusable(true); setFocusableInTouchMode(true); requestFocus();
            prefs=c.getSharedPreferences("arcade",MODE_PRIVATE);
            game.high=prefs.getInt("high",0); savedHigh=game.high; sound=prefs.getBoolean("sound",true);
            setContentDescription("PAC MAZE. 十字キー・左スティックで移動。AまたはSTARTで開始・一時停止。画面スワイプでも移動できます。");
            try { tone=new ToneGenerator(AudioManager.STREAM_MUSIC,35); } catch(RuntimeException ignored) { }
        }
        void toggleSound() { sound=!sound; save(); }
        void save() { prefs.edit().putInt("high",game.high).putBoolean("sound",sound).apply(); savedHigh=game.high; }
        void release() { if(tone!=null) { tone.release(); tone=null; } }
        void text(Canvas c,String s,float x,float y,float size,int color) {
            paint.setStyle(Paint.Style.FILL); paint.setColor(color); paint.setTextSize(size);
            paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); c.drawText(s,x,y,paint);
        }
        void center(Canvas c,String s,float x,float y,float size,int color) {
            paint.setTextSize(size); paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            text(c,s,x-paint.measureText(s)/2,y,size,color);
        }
        void box(Canvas c,float x,float y,float w,float h,float radius,int color) {
            paint.setColor(color); paint.setStyle(Paint.Style.FILL); rect.set(x,y,x+w,y+h); c.drawRoundRect(rect,radius,radius,paint);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            long now=System.nanoTime(); float dt=last==0?0:Math.min(0.05f,(now-last)/1_000_000_000f); last=now;
            if(running) { clock+=dt; game.update(dt); }
            if(game.high!=savedHigh) save();
            if(sound&&tone!=null&&game.soundEvent>0) {
                int type=switch(game.soundEvent) { case 2 -> ToneGenerator.TONE_PROP_ACK; case 3,5 -> ToneGenerator.TONE_PROP_BEEP2; case 4 -> ToneGenerator.TONE_SUP_ERROR; default -> ToneGenerator.TONE_PROP_BEEP; };
                tone.startTone(type,game.soundEvent==1?25:140); game.soundEvent=0;
            }
            canvas.drawColor(BG);
            float width=getWidth()-getPaddingLeft()-getPaddingRight(),height=getHeight()-getPaddingTop()-getPaddingBottom();
            landscape=width>height;
            float vw=landscape?840:440,vh=landscape?520:780;
            scale=Math.min(width/vw,height/vh); offsetX=getPaddingLeft()+(width-vw*scale)/2; offsetY=getPaddingTop()+(height-vh*scale)/2;
            canvas.save(); canvas.translate(offsetX,offsetY); canvas.scale(scale,scale);
            boardX=31; boardY=landscape?88:160;
            text(canvas,"PAC",31,49,31,YELLOW); text(canvas,"MAZE",99,49,31,WHITE);
            text(canvas,"THE POCKET ARCADE",landscape?244:31,landscape?45:70,10,MUTED);
            box(canvas,landscape?460:329,27,80,25,12,0xff183337);
            center(canvas,"●  1 PLAYER",landscape?500:369,44,10,CYAN);
            if(!landscape) { stat(canvas,"SCORE",String.format(java.util.Locale.US,"%06d",game.score),31,103); stat(canvas,"BEST",String.format(java.util.Locale.US,"%06d",game.high),183,103); stat(canvas,"STAGE",String.format(java.util.Locale.US,"%02d",game.level),337,103); }
            drawMaze(canvas);
            if(landscape) {
                stat(canvas,"SCORE",String.format(java.util.Locale.US,"%06d",game.score),460,96);
                stat(canvas,"BEST",String.format(java.util.Locale.US,"%06d",game.high),650,96);
                stat(canvas,"STAGE",String.format(java.util.Locale.US,"%02d",game.level),460,160);
                text(canvas,"LIVES   "+"● ".repeat(Math.max(0,game.lives)),650,185,17,YELLOW);
                drawControls(canvas,460,230);
            } else {
                text(canvas,"LIVES",31,582,10,MUTED); text(canvas,"● ".repeat(Math.max(0,game.lives)),73,584,17,YELLOW);
                text(canvas,game.remaining+" DOTS LEFT",298,582,11,MUTED);
                drawControls(canvas,31,607);
            }
            if(game.state!=Game.State.PLAYING) overlay(canvas);
            canvas.restore();
            if(running) postInvalidateOnAnimation();
        }
        void stat(Canvas c,String label,String value,float x,float y) { text(c,label,x,y,10,MUTED); text(c,value,x,y+27,24,WHITE); }
        void drawMaze(Canvas c) {
            box(c,boardX-7,boardY-7,392,410,14,0xff0e172c);
            c.save(); c.translate(boardX,boardY);
            for(int y=0;y<Game.H;y++) for(int x=0;x<Game.W;x++) {
                float px=x*18,py=y*18;
                if(game.wall(x,y)) {
                    box(c,px+1.2f,py+1.2f,15.6f,15.6f,4,0xff123553);
                    paint.setColor(0xff2776a8); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1);
                    rect.set(px+2,py+2,px+16,py+16); c.drawRoundRect(rect,3,3,paint); paint.setStyle(Paint.Style.FILL);
                } else if(game.pellets[y][x]>0) {
                    paint.setColor(game.pellets[y][x]==2?YELLOW:0xffffd9a3);
                    float r=game.pellets[y][x]==2?3.6f+(float)Math.sin(clock*6)*0.6f:1.6f;
                    c.drawCircle(px+9,py+9,r,paint);
                }
            }
            // The gate marks the ghosts' home, without blocking the maze graph.
            box(c,180,158,18,2,1,0xffffa5d5);
            for(int i=0;i<4;i++) drawGhost(c,game.ghosts[i],i);
            float px=game.player.screenX()*18+9,py=game.player.screenY()*18+9;
            drawPlayer(c,px,py);
            if(px<9) drawPlayer(c,px+Game.W*18,py);
            if(px>(Game.W-1)*18+9) drawPlayer(c,px-Game.W*18,py);
            c.restore();
            if(game.power>0) {
                box(c,boardX,boardY+Game.H*18+1,378*(game.power/8),3,1,CYAN);
            }
        }
        void drawPlayer(Canvas c,float x,float y) {
            float mouth=12+26*Math.abs((float)Math.sin(clock*12));
            float shrink=game.state==Game.State.DYING?Math.max(0,game.timer/1.25f):1;
            paint.setColor(YELLOW); paint.setStyle(Paint.Style.FILL);
            int d=game.player.dir<0?Game.LEFT:game.player.dir;
            rect.set(x-7.8f*shrink,y-7.8f*shrink,x+7.8f*shrink,y+7.8f*shrink);
            c.drawArc(rect,d*90+mouth,360-mouth*2,true,paint);
        }
        void drawGhost(Canvas c,Game.Actor g,int id) {
            float x=g.screenX()*18+9,y=g.screenY()*18+9;
            ghostShape(c,g,id,x,y);
            if(x<9) ghostShape(c,g,id,x+378,y);
            if(x>369) ghostShape(c,g,id,x-378,y);
        }
        void ghostShape(Canvas c,Game.Actor g,int id,float x,float y) {
            boolean scared=game.power>0&&g.wait<=0;
            paint.setColor(scared?(game.power<2&&((int)(clock*8)%2==0)?WHITE:0xff596bff):COLORS[id]);
            path.reset(); path.moveTo(x-7,y+7); path.lineTo(x-7,y);
            path.cubicTo(x-7,y-10,x+7,y-10,x+7,y); path.lineTo(x+7,y+7);
            for(int j=0;j<4;j++) path.lineTo(x+7-j*4.67f,y+(j%2==0?4:7));
            path.close(); c.drawPath(path,paint);
            paint.setColor(WHITE); c.drawCircle(x-3,y-1,2.5f,paint); c.drawCircle(x+3,y-1,2.5f,paint);
            paint.setColor(0xff172745); float ex=g.dir<0?0:Game.DX[g.dir],ey=g.dir<0?0:Game.DY[g.dir];
            c.drawCircle(x-3+ex,y-1+ey,1.25f,paint); c.drawCircle(x+3+ex,y-1+ey,1.25f,paint);
        }
        void drawControls(Canvas c,float x,float y) {
            box(c,x,y,378,112,14,0xff101a2f);
            float cx=x+64,cy=y+55;
            box(c,cx-17,cy-43,34,86,7,0xff23334d); box(c,cx-43,cy-17,86,34,7,0xff23334d);
            center(c,"▲",cx,cy-23,13,WHITE); center(c,"▼",cx,cy+33,13,WHITE);
            center(c,"◀",cx-29,cy+5,13,WHITE); center(c,"▶",cx+29,cy+5,13,WHITE);
            text(c,"D-PAD / L-STICK",x+122,y+32,12,WHITE);
            text(c,"Move · eat · escape",x+122,y+53,11,MUTED);
            text(c,"Y  SOUND "+(sound?"ON":"OFF"),x+122,y+85,11,CYAN);
            box(c,x+300,y+19,57,57,28,YELLOW); center(c,"A",x+328.5f,y+56,22,BG);
            center(c,"START / PAUSE",x+325,y+97,8,MUTED);
            String name=controller.length()>46?controller.substring(0,43)+"…":controller;
            text(c,name,x,y+138,10,MUTED);
            text(c,"POWER DOTS  →  CHASE THE GHOSTS",x,y+157,10,CYAN);
        }
        void overlay(Canvas c) {
            float cx=boardX+189,cy=boardY+198;
            box(c,boardX+10,cy-80,358,160,16,0xf0081021);
            String title=switch(game.state) {
                case TITLE -> "READY TO CHASE?"; case READY -> "READY!";
                case PAUSED -> "PAUSED"; case DYING -> "CAUGHT!";
                case CLEAR -> "MAZE COMPLETE"; case OVER -> "GAME OVER"; default -> "";
            };
            center(c,title,cx,cy-26,25,YELLOW);
            String subtitle=switch(game.state) {
                case TITLE -> "Every dot. Every turn. One more run.";
                case READY -> "STAGE "+game.level; case PAUSED -> "Take a breath. Your maze is waiting.";
                case DYING -> game.lives>0?game.lives+" LIVES LEFT":"FINAL SCORE  "+game.score;
                case CLEAR -> "Next stage, faster ghosts."; case OVER -> "SCORE  "+game.score+"     BEST  "+game.high; default -> "";
            };
            center(c,subtitle,cx,cy+2,12,WHITE);
            if(game.state==Game.State.TITLE||game.state==Game.State.PAUSED||game.state==Game.State.OVER) {
                box(c,cx-109,cy+24,218,33,16,0xff26394a);
                center(c,game.state==Game.State.PAUSED?"A / START  ·  RESUME":"A / START  ·  PLAY",cx,cy+46,12,CYAN);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float x=(e.getX()-offsetX)/scale,y=(e.getY()-offsetY)/scale;
            float controlX=landscape?460:31,controlY=landscape?230:607;
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN) { downX=x; downY=y; swiped=false; return true; }
            if(e.getActionMasked()==MotionEvent.ACTION_MOVE) {
                float dx=x-downX,dy=y-downY;
                if(Math.max(Math.abs(dx),Math.abs(dy))>18) {
                    game.direction(Math.abs(dx)>Math.abs(dy)?(dx>0?Game.RIGHT:Game.LEFT):(dy>0?Game.DOWN:Game.UP));
                    downX=x; downY=y; swiped=true;
                }
                return true;
            }
            if(e.getActionMasked()==MotionEvent.ACTION_UP) {
                if(!swiped) {
                    if(x>controlX+115&&x<controlX+285&&y>controlY+60&&y<controlY+112) toggleSound();
                    else if(x>=controlX+15&&x<controlX+110&&y>controlY&&y<controlY+112) {
                        float dx=x-controlX-64,dy=y-controlY-55;
                        game.direction(Math.abs(dx)>Math.abs(dy)?(dx>0?Game.RIGHT:Game.LEFT):(dy>0?Game.DOWN:Game.UP));
                    } else game.action();
                    performClick();
                }
                return true;
            }
            return true;
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
