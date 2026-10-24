package com.ab25cq.games;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import com.ab25cq.games.billing.DonationBilling;
import com.ab25cq.games.pipe.PipeBrosActivity;
import com.ab25cq.games.maze.PacMazeActivity;
import com.ab25cq.games.tank.TankActivity;
import com.ab25cq.games.invaders.InvadersActivity;
import com.ab25cq.games.blocks.BlocksActivity;
import java.util.Locale;

public final class TitleActivity extends Activity {
    private static final String[] TITLES={"PIPE BROS","PAC MAZE","TANK GUARD","STAR DEFENDER","BLOCK DROP"};
    private static final String[] TAGS={"01 / ACTION","02 / MAZE","03 / TANK","04 / SHOOTER","05 / PUZZLE"};
    private static final String[] CAPTIONS={"BUMP. FLIP. KICK.","EVERY DOT. EVERY TURN.","DEFEND THE LAST OUTPOST.","HOLD THE LINE. AIM HIGH.","FIND YOUR NEXT LINE."};
    private static final String[] PREFS={"pipe-bros","arcade","tank-guard","star-defender","block-drop"};
    private static final Class<?>[] GAMES={PipeBrosActivity.class,PacMazeActivity.class,TankActivity.class,InvadersActivity.class,BlocksActivity.class};
    private static final int[] ACCENTS={0xff50dfad,0xffffc45b,0xffff997c,0xff76e8e3,0xffc6a0ec};
    private int selected,axisDirection;
    private boolean launching;
    private GameCard[] cards;
    private DonationBilling donation;
    private Button donateButton;
    private static final int BG=0xff080d1c,WHITE=0xffedf5ff,MUTED=0xff8399b6,GREEN=0xff50dfad,GOLD=0xffffc45b;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        selected=state==null?getPreferences(MODE_PRIVATE).getInt("selected",0):state.getInt("selected",0);
        selected=Math.max(0,Math.min(TITLES.length,selected));
        donation=new DonationBilling(this,this::updateDonation);
        buildMenu();
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private TextView label(String text,int size,int color) {
        TextView v=new TextView(this); v.setText(text); v.setTextSize(size); v.setTextColor(color);
        v.setGravity(Gravity.CENTER); return v;
    }
    private void buildMenu() {
        int previousSelection=selected;
        boolean wide=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        TextView brand=label("AB25CQ GAMES",wide?25:32,WHITE);
        brand.setTypeface(Typeface.MONOSPACE,Typeface.BOLD); brand.setPadding(0,dp(12),0,0);
        root.addView(brand,new LinearLayout.LayoutParams(-1,-2));
        TextView subtitle=label("Choose a game to start",14,MUTED); subtitle.setPadding(0,dp(3),0,dp(8));
        root.addView(subtitle,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout choices=new LinearLayout(this);choices.setOrientation(LinearLayout.VERTICAL);
        choices.setPadding(dp(12),0,dp(12),0);cards=new GameCard[TITLES.length];
        for(int i=0;i<cards.length;i++)cards[i]=new GameCard(i);
        donateButton=new Button(this);donateButton.setAllCaps(false);donateButton.setTextSize(15);donateButton.setTextColor(GREEN);
        donateButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff183337));
        donateButton.setOnClickListener(v->donation.buy());
        donateButton.setOnFocusChangeListener((v,focused)->{ if(focused) { selected=TITLES.length;for(GameCard card:cards)card.invalidate(); } });
        updateDonation();
        int columns=wide?3:2,rows=(cards.length+1+columns-1)/columns;
        for(int row=0;row<rows;row++) {
            LinearLayout pair=new LinearLayout(this);pair.setOrientation(LinearLayout.HORIZONTAL);
            for(int col=0;col<columns;col++) {
                int index=row*columns+col;
                LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-1,1);
                params.setMargins(dp(4),dp(4),dp(4),dp(4));
                pair.addView(index<cards.length?cards[index]:index==cards.length?donateButton:new View(this),params);
            }
            choices.addView(pair,new LinearLayout.LayoutParams(-1,0,1));
        }
        root.addView(choices,new LinearLayout.LayoutParams(-1,0,1));
        TextView help=label("D-pad / Left stick: select   A / START: play\nTap a game to start",12,MUTED);
        help.setPadding(dp(8),dp(7),dp(8),dp(10)); root.addView(help,new LinearLayout.LayoutParams(-1,-2));
        root.setOnApplyWindowInsetsListener((v,insets)-> {
            Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom); return WindowInsets.CONSUMED;
        });
        setContentView(root); select(previousSelection); root.requestApplyInsets();
    }
    private void select(int index) {
        selected=Math.max(0,Math.min(TITLES.length,index));
        if(cards!=null) { if(selected==cards.length)donateButton.requestFocus();else cards[selected].requestFocus();for(GameCard card:cards)card.invalidate(); }
    }
    private void updateDonation() {
        if(donateButton!=null&&donation!=null) { donateButton.setText(donation.label());donateButton.setContentDescription(donation.label()); }
    }
    private void launch(int index) {
        if(index==TITLES.length) { donation.buy();return; }
        if(launching)return;
        selected=index; launching=true;
        getPreferences(MODE_PRIVATE).edit().putInt("selected",index).apply();
        startActivity(new Intent(this,GAMES[index]));
    }
    @Override protected void onResume() {
        super.onResume(); launching=false; axisDirection=0;
        if(cards!=null)select(selected);
        if(donation!=null)donation.refresh();
    }
    @Override protected void onDestroy() { if(donation!=null)donation.close();super.onDestroy(); }
    @Override protected void onSaveInstanceState(Bundle state) { state.putInt("selected",selected); super.onSaveInstanceState(state); }
    @Override public void onConfigurationChanged(Configuration config) { super.onConfigurationChanged(config); buildMenu(); }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(focus&&getWindow().getDecorView().getWindowInsetsController()!=null) {
            WindowInsetsController controller=getWindow().getDecorView().getWindowInsetsController();
            controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsets.Type.systemBars());
        }
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int key=e.getKeyCode();
        int direction=switch(key) {
            case KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_A,KeyEvent.KEYCODE_W -> -1;
            case KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_D,KeyEvent.KEYCODE_S -> 1;
            default -> 0;
        };
        if(direction!=0) {
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0) {
                boolean vertical=key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_W||key==KeyEvent.KEYCODE_S;
                int step=vertical?(getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE?3:2):1;
                select(selected+direction*step);
            }
            return true;
        }
        if(key==KeyEvent.KEYCODE_BUTTON_A||key==KeyEvent.KEYCODE_BUTTON_START||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_SPACE||key==KeyEvent.KEYCODE_DPAD_CENTER) {
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)launch(selected);
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private float axis(MotionEvent event,int axis) {
        InputDevice device=event.getDevice();
        InputDevice.MotionRange range=device==null?null:device.getMotionRange(axis,event.getSource());
        float flat=Math.max(.35f,range==null?0:range.getFlat());
        float value=event.getAxisValue(axis); return Math.abs(value)>flat?value:0;
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if(e.isFromSource(InputDevice.SOURCE_JOYSTICK)&&e.getActionMasked()==MotionEvent.ACTION_MOVE) {
            float x=axis(e,MotionEvent.AXIS_HAT_X),y=axis(e,MotionEvent.AXIS_HAT_Y);
            if(x==0&&y==0) { x=axis(e,MotionEvent.AXIS_X); y=axis(e,MotionEvent.AXIS_Y); }
            float value=Math.abs(x)>Math.abs(y)?x:y;
            int direction=value>0?1:value<0?-1:0;
            if(direction!=0&&direction!=axisDirection) {
                int step=Math.abs(y)>=Math.abs(x)?(getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE?3:2):1;
                select(selected+direction*step);
            }
            axisDirection=direction; return true;
        }
        return super.dispatchGenericMotionEvent(e);
    }
    private final class GameCard extends View {
        private final int index;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect=new RectF();
        GameCard(int index) {
            super(TitleActivity.this); this.index=index; setFocusable(true); setClickable(true);
            setContentDescription(TITLES[index]+". Press A / START or tap to play.");
            setOnClickListener(v->launch(index));
            setOnFocusChangeListener((v,focus)-> { if(focus) { selected=index; for(GameCard card:cards)card.invalidate(); } });
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info); info.setClassName(Button.class.getName());
        }
        private void box(Canvas c,float x,float y,float w,float h,int color) {
            paint.setColor(color); paint.setStyle(Paint.Style.FILL); c.drawRect(x,y,x+w,y+h,paint);
        }
        private void text(Canvas c,String s,float x,float y,int size,int color) {
            paint.setStyle(Paint.Style.FILL); paint.setColor(color); paint.setTextSize(size); paint.setTypeface(Typeface.MONOSPACE); c.drawText(s,x,y,paint);
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            int accent=ACCENTS[index];
            paint.setColor(selected==index?0xff244458:0xff142339);
            rect.set(0,0,getWidth(),getHeight()); c.drawRoundRect(rect,dp(14),dp(14),paint);
            if(selected==index) {
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(2)); paint.setColor(accent);
                rect.inset(dp(2),dp(2)); c.drawRoundRect(rect,dp(13),dp(13),paint); paint.setStyle(Paint.Style.FILL);
            }
            if(getWidth()<dp(220)||getHeight()<dp(200)) {
                text(c,TAGS[index],dp(10),dp(21),dp(10),accent);
                int titleSize=dp(16);paint.setTypeface(Typeface.MONOSPACE);paint.setTextSize(titleSize);
                while(paint.measureText(TITLES[index])>getWidth()-dp(20)&&titleSize>dp(11))paint.setTextSize(--titleSize);
                text(c,TITLES[index],dp(10),dp(46),titleSize,WHITE);
                float thumb=Math.min((getWidth()-dp(20))/320f,(getHeight()-dp(64))/122f);
                if(thumb>0) {
                    c.save();c.translate((getWidth()-320*thumb)/2,dp(55));c.scale(thumb,thumb);c.translate(-20,-42);
                    preview(c);c.restore();
                }
                return;
            }
            float scale=Math.min(getWidth()/360f,getHeight()/260f);
            c.save(); c.translate((getWidth()-360*scale)/2,(getHeight()-260*scale)/2); c.scale(scale,scale);
            text(c,TAGS[index],20,29,12,accent);
            preview(c);
            text(c,TITLES[index],20,191,26,WHITE);
            text(c,CAPTIONS[index],20,215,12,MUTED);
            int high=getSharedPreferences(PREFS[index],MODE_PRIVATE).getInt("high",0);
            text(c,"BEST "+String.format(Locale.US,"%06d",high),20,242,12,accent);
            text(c,selected==index?"A / START >":"TAP TO PLAY",222,242,12,accent);
            c.restore();
        }
        private void pipePreview(Canvas c) {
            box(c,20,42,320,122,0xff0d1c30);
            for(int i=0;i<3;i++) {
                int y=65+i*43;
                box(c,20,y,110,8,0xffcf794b); box(c,230,y,110,8,0xffcf794b);
                box(c,20,y,110,2,GOLD); box(c,230,y,110,2,GOLD);
            }
            box(c,20,44,40,15,0xff247a68); box(c,50,42,10,20,GREEN);
            box(c,300,44,40,15,0xff247a68); box(c,300,42,10,20,GREEN);
            box(c,164,116,32,20,0xff285a9e); text(c,"POW",168,130,12,WHITE);
            box(c,92,80,16,5,GOLD); box(c,89,85,23,4,GOLD); box(c,94,89,14,10,0xffffcea5);
            box(c,90,99,22,6,GOLD); box(c,94,99,14,13,0xff608df0);
            box(c,240,87,25,17,GREEN); box(c,244,89,5,5,WHITE); box(c,256,89,5,5,WHITE);
            box(c,20,155,320,6,0xffcf794b);
        }
        private void preview(Canvas c) {
            if(index==0)pipePreview(c);else if(index==1)mazePreview(c);else if(index==2)tankPreview(c);else if(index==3)invaderPreview(c);else blockPreview(c);
        }
        private void blockPreview(Canvas c) {
            box(c,20,42,320,122,0xff101d32);
            int[] colors={0xff76e8e3,0xffffd66c,0xffc6a0ec,0xff739eff,0xffffad71,0xff50dfad,0xffff7f99};
            for(int col=0;col<10;col++)for(int row=0;row<2+(col*7)%4;row++) {
                if(col==6)continue;
                box(c,71+col*18,145-row*18,16,16,colors[(col+row)%7]);
            }
            box(c,161,54,16,16,colors[2]);box(c,143,72,16,16,colors[2]);box(c,161,72,16,16,colors[2]);box(c,179,72,16,16,colors[2]);
        }
        private void invaderPreview(Canvas c) {
            box(c,20,42,320,122,0xff0c1830);
            String[] pattern={"00111100","01111110","11011011","11111111","00100100","01000010"};
            for(int row=0;row<3;row++)for(int col=0;col<6;col++)for(int y=0;y<6;y++)for(int x=0;x<8;x++)if(pattern[y].charAt(x)=='1')
                box(c,47+col*46+x*2,52+row*23+y*2,2,2,row==0?0xffff9dc6:0xff76e8e3);
            for(int i=0;i<4;i++)box(c,48+i*77,129,39,9,0xff43bd98);
            box(c,164,149,32,9,GOLD);box(c,177,141,6,8,GOLD);box(c,179,114,3,8,GOLD);
        }
        private void tankPreview(Canvas c) {
            box(c,20,42,320,122,0xff17252c);
            for(int i=0;i<6;i++) {
                box(c,45+i*46,62,24,20,0xffa65e43);box(c,45+i*46,62,24,3,0xffe59b66);
                box(c,45+i*46,108,24,20,0xffa65e43);
            }
            box(c,195,86,54,16,0xff1b4f79);box(c,200,91,42,3,0xff3b88b5);
            box(c,149,139,22,22,0xff384957);box(c,153,142,14,15,GOLD);
            previewTank(c,119,143,GOLD);previewTank(c,291,93,0xffff8e7d);
            box(c,117,98,4,7,GOLD);box(c,289,123,4,7,0xffff8e7d);
        }
        private void previewTank(Canvas c,float x,float y,int color) {
            box(c,x-13,y-13,5,26,0xff6b8493);box(c,x+8,y-13,5,26,0xff6b8493);
            box(c,x-7,y-10,14,22,color);box(c,x-4,y-5,8,10,0xff384957);box(c,x-2,y-22,4,18,color);
        }
        private void mazePreview(Canvas c) {
            box(c,20,42,320,122,0xff0d1c30);
            String[] map=com.ab25cq.games.maze.Game.MAP;
            float tile=12,xx=54,yy=47;
            for(int row=0;row<9;row++)for(int col=0;col<21;col++) {
                char cell=map[row].charAt(col);
                if(cell=='#')box(c,xx+col*tile,yy+row*tile,10,10,0xff286c9b);
                else if(cell=='.'||cell=='o') { paint.setColor(GOLD); c.drawCircle(xx+col*tile+5,yy+row*tile+5,cell=='o'?3:1.5f,paint); }
            }
            paint.setColor(GOLD); rect.set(90,76,110,96); c.drawArc(rect,28,304,true,paint);
            box(c,244,112,20,18,0xffff7f86); box(c,247,115,5,5,WHITE); box(c,257,115,5,5,WHITE);
        }
    }
}
