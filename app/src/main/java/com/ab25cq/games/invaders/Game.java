package com.ab25cq.games.invaders;

import java.util.ArrayList;
import java.util.Random;

/** Fixed 120 Hz space-defense simulation, independent from Android. */
public final class Game {
    public static final int W=416,H=480,COLS=10,ROWS=5,SHIP_Y=446;
    public static final int COVER_Y=350,CELL=4,COVER_W=14,COVER_H=10;
    public enum State { TITLE,PLAYING,PAUSED,CLEAR,OVER }
    public static final class Alien {
        public final int row,col;
        public boolean alive=true;
        public Alien(int row,int col) { this.row=row;this.col=col; }
    }
    public static final class Bullet {
        public float x,y;
        public final boolean friendly;
        public boolean alive=true;
        public Bullet(float x,float y,boolean friendly) { this.x=x;this.y=y;this.friendly=friendly; }
    }
    public static final class Burst {
        public final float x,y;
        public final int color;
        public float time=.45f;
        Burst(float x,float y,int color) { this.x=x;this.y=y;this.color=color; }
    }
    public final ArrayList<Alien> aliens=new ArrayList<>();
    public final ArrayList<Bullet> bullets=new ArrayList<>();
    public final ArrayList<Burst> bursts=new ArrayList<>();
    public final boolean[][][] cover=new boolean[4][COVER_H][COVER_W];
    public State state=State.TITLE;
    public int level=1,score,high,lives=3,remaining=ROWS*COLS,soundEvent,march=1;
    public float playerX=W/2f,formationX,formationY,shield=2.5f,respawn,shotTimer,enemyTimer=1.4f,clearTimer,elapsed;
    public float ufoX=-40,ufoTimer=18;
    public boolean playerAlive=true,ufoActive;
    public String overReason="";
    private float movement,accumulator;
    private boolean firing,extraLife,shotQueued;
    private final Random random=new Random(109);
    public Game() { setup(); }
    public void move(float value) { movement=Math.max(-1,Math.min(1,value)); }
    public void shoot(boolean pressed) { firing=pressed; }
    public void requestShot() { if(state==State.PLAYING&&playerAlive)shotQueued=true; }
    public void releaseInput() { movement=0;firing=shotQueued=false; }
    public void action() {
        if(state==State.TITLE||state==State.OVER)start();
        else if(state==State.PAUSED) { state=State.PLAYING;releaseInput(); }
        else if(state==State.PLAYING)pause();
    }
    public void pause() { if(state==State.PLAYING)state=State.PAUSED;releaseInput(); }
    public void start() { score=0;lives=3;level=1;elapsed=0;extraLife=false;setup();state=State.PLAYING; }
    private void setup() {
        aliens.clear();bullets.clear();bursts.clear();remaining=ROWS*COLS;
        for(int r=0;r<ROWS;r++)for(int c=0;c<COLS;c++)aliens.add(new Alien(r,c));
        for(int b=0;b<4;b++)for(int y=0;y<COVER_H;y++)for(int x=0;x<COVER_W;x++)
            cover[b][y][x]=!(y<2&&(x<2-y||x>=COVER_W-2+y))&&!(y>=6&&x>=4&&x<=9);
        formationX=0;formationY=Math.min(35,(level-1)*5);march=1;playerX=W/2f;playerAlive=true;
        shield=2.5f;respawn=0;shotTimer=0;enemyTimer=1.4f;ufoActive=false;ufoX=-40;ufoTimer=18;overReason="";releaseInput();
    }
    public float alienX(Alien a) { return 44+a.col*34+formationX; }
    public float alienY(Alien a) { return 76+a.row*28+formationY; }
    public static int coverX(int bunker) { return 30+bunker*100; }
    public void update(float dt) {
        accumulator+=Math.min(.1f,Math.max(0,dt));
        while(accumulator>=1f/120) { step(1f/120);accumulator-=1f/120; }
    }
    private void step(float dt) {
        if(state==State.TITLE||state==State.PAUSED||state==State.OVER)return;
        elapsed+=dt;
        for(Burst b:bursts)b.time-=dt;bursts.removeIf(b->b.time<=0);
        if(state==State.CLEAR) {
            clearTimer-=dt;if(clearTimer<=0) { level++;setup();state=State.PLAYING; }return;
        }
        shield=Math.max(0,shield-dt);shotTimer=Math.max(0,shotTimer-dt);
        if(playerAlive) {
            playerX=Math.max(14,Math.min(W-14,playerX+movement*185*dt));
            if((firing||shotQueued)&&shotTimer<=0&&countShots(true)<2) {
                bullets.add(new Bullet(playerX,SHIP_Y-17,true));shotQueued=false;shotTimer=.24f;soundEvent=1;
            }
        } else {
            respawn-=dt;
            if(respawn<=0) { playerAlive=true;playerX=W/2f;shield=2.5f;releaseInput(); }
        }
        float min=W,max=0;
        for(Alien a:aliens)if(a.alive) { min=Math.min(min,alienX(a)-11);max=Math.max(max,alienX(a)+11); }
        float speed=14+Math.min(24,level*3)+(ROWS*COLS-remaining)*1.55f;
        float dx=march*speed*dt;
        if(min+dx<14||max+dx>W-14) {
            formationX+=march>0?W-14-max:14-min;formationY+=14;march=-march;soundEvent=2;
        } else formationX+=dx;
        for(Alien a:aliens)if(a.alive) {
            float x=alienX(a),y=alienY(a);
            if(y+10>=SHIP_Y-14) { end("INVADERS LANDED");return; }
            if(y+10>=COVER_Y&&y-10<COVER_Y+COVER_H*CELL)damageCover(x,y,15);
        }
        enemyTimer-=dt;
        if(enemyTimer<=0&&countShots(false)<(level>=4?6:4)) {
            int column=random.nextInt(COLS);Alien shooter=null;
            for(int attempt=0;attempt<COLS&&shooter==null;attempt++) {
                int col=(column+attempt)%COLS;
                for(Alien a:aliens)if(a.alive&&a.col==col&&(shooter==null||a.row>shooter.row))shooter=a;
            }
            if(shooter!=null)bullets.add(new Bullet(alienX(shooter),alienY(shooter)+13,false));
            enemyTimer=Math.max(.2f,.95f-level*.05f-(ROWS*COLS-remaining)*.008f);
        }
        if(!ufoActive) {
            ufoTimer-=dt;if(ufoTimer<=0) { ufoActive=true;ufoX=-24; }
        } else {
            ufoX+=75*dt;
            if(ufoX>W+24) { ufoActive=false;ufoTimer=18+random.nextFloat()*8; }
        }
        for(Bullet b:bullets) {
            if(!b.alive)continue;
            b.y+=(b.friendly?-380:145+Math.min(80,level*7))*dt;
            if(b.y<0||b.y>H) { b.alive=false;continue; }
            if(damageCover(b.x,b.y,b.friendly?5:8)) { b.alive=false;bursts.add(new Burst(b.x,b.y,0xff50dfad));continue; }
            if(b.friendly) {
                if(ufoActive&&Math.abs(b.x-ufoX)<20&&Math.abs(b.y-36)<10) {
                    ufoActive=false;ufoTimer=20;addScore(new int[]{50,100,150,300}[random.nextInt(4)]);
                    b.alive=false;bursts.add(new Burst(ufoX,36,0xffff9dc6));soundEvent=5;continue;
                }
                for(Alien a:aliens)if(a.alive&&Math.abs(b.x-alienX(a))<12&&Math.abs(b.y-alienY(a))<10) {
                    a.alive=false;remaining--;b.alive=false;addScore(a.row==0?30:a.row<=2?20:10);
                    bursts.add(new Burst(alienX(a),alienY(a),0xff76e8e3));soundEvent=3;break;
                }
            } else if(playerAlive&&Math.abs(b.x-playerX)<14&&Math.abs(b.y-SHIP_Y)<11) {
                b.alive=false;
                if(shield<=0) {
                    playerAlive=false;lives--;respawn=1.15f;releaseInput();bursts.add(new Burst(playerX,SHIP_Y,0xffffc45b));soundEvent=4;
                    if(lives<=0) { end("NO SHIPS LEFT");break; }
                }
            }
        }
        for(int i=0;i<bullets.size();i++) {
            Bullet a=bullets.get(i);if(!a.alive)continue;
            for(int j=i+1;j<bullets.size();j++) {
                Bullet b=bullets.get(j);
                if(b.alive&&a.friendly!=b.friendly&&Math.abs(a.x-b.x)<4&&Math.abs(a.y-b.y)<7) { a.alive=b.alive=false;break; }
            }
        }
        bullets.removeIf(b->!b.alive);
        if(state==State.PLAYING&&remaining==0) {
            state=State.CLEAR;clearTimer=2.5f;addScore(level*500);releaseInput();soundEvent=5;
        }
    }
    private int countShots(boolean friendly) { int n=0;for(Bullet b:bullets)if(b.alive&&b.friendly==friendly)n++;return n; }
    private boolean damageCover(float x,float y,float radius) {
        boolean hit=false;
        // A projectile must touch an intact cell before its crater can remove neighboring cells.
        for(int b=0;b<4;b++)for(int yy=0;yy<COVER_H;yy++)for(int xx=0;xx<COVER_W;xx++) {
            if(cover[b][yy][xx]&&Math.abs(x-(coverX(b)+xx*CELL+2))<=3&&Math.abs(y-(COVER_Y+yy*CELL+2))<=4)hit=true;
        }
        if(hit)for(int b=0;b<4;b++)for(int yy=0;yy<COVER_H;yy++)for(int xx=0;xx<COVER_W;xx++) {
            float dx=x-(coverX(b)+xx*CELL+2),dy=y-(COVER_Y+yy*CELL+2);
            if(dx*dx+dy*dy<=radius*radius)cover[b][yy][xx]=false;
        }
        return hit;
    }
    private void addScore(int points) {
        score+=points;high=Math.max(high,score);
        if(score>=5000&&!extraLife) { lives++;extraLife=true; }
    }
    private void end(String reason) { state=State.OVER;overReason=reason;releaseInput();soundEvent=4; }
}
