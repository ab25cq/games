package com.ab25cq.games.pipe;

import java.util.ArrayList;
import java.util.Random;

/** Fixed-step simulation; no Android dependencies. Coordinates are in a 640 x 480 arena. */
public final class Game {
    public static final float W=640,H=480,PW=22,PH=30,EW=26,EH=22;
    public enum State { TITLE, PLAYING, PAUSED, DYING, CLEAR, OVER }
    public static final class Platform {
        public final float x,y,w;
        public float bump;
        Platform(float x,float y,float w) { this.x=x; this.y=y; this.w=w; }
    }
    public static final class Enemy {
        public float x,y,vx,vy,flipped,age;
        public int kind;
        public boolean grounded;
        Enemy(float x,float y,float vx,int kind) { this.x=x; this.y=y; this.vx=vx; this.kind=kind; }
    }
    public static final class Spark {
        public float x,y,vx,vy,life;
        public int color;
        Spark(float x,float y,float vx,float vy,int color) { this.x=x; this.y=y; this.vx=vx; this.vy=vy; this.color=color; life=.6f; }
    }
    public final Platform[] platforms={new Platform(0,386,230),new Platform(410,386,230),new Platform(110,282,420),new Platform(0,178,240),new Platform(400,178,240)};
    public final ArrayList<Enemy> enemies=new ArrayList<>();
    public final ArrayList<Spark> sparks=new ArrayList<>();
    private final Random random=new Random(7);
    public State state=State.TITLE;
    public float x=270,y=430,vx,vy,invincible,timer,elapsed,spawnTimer,fireX=-40,fireY;
    public int score,high,lives=3,level=1,killed,spawned,total=6,pow=3,soundEvent;
    public boolean grounded=true;
    private float movement,accumulator;
    private boolean jumpHeld,jumpQueued,extraLife;
    public void move(float direction) { movement=Math.max(-1,Math.min(1,direction)); }
    public void jump(boolean pressed) {
        if(pressed&&!jumpHeld&&state==State.PLAYING) jumpQueued=true;
        jumpHeld=pressed;
    }
    public void releaseInput() { movement=0; jumpHeld=false; jumpQueued=false; }
    public void action() {
        if(state==State.TITLE||state==State.OVER) start();
        else if(state==State.PAUSED) { state=State.PLAYING; releaseInput(); }
        else if(state==State.PLAYING) pause();
    }
    public void pause() { if(state==State.PLAYING) state=State.PAUSED; releaseInput(); }
    public void start() {
        score=0; lives=3; level=1; extraLife=false; elapsed=0; setup(); state=State.PLAYING;
    }
    private void setup() {
        enemies.clear(); sparks.clear(); killed=spawned=0; total=5+level; pow=3; spawnTimer=1; fireX=-40;
        for(Platform p:platforms) p.bump=0;
        respawn();
    }
    private void respawn() { x=270; y=430; vx=vy=0; grounded=true; invincible=2.5f; releaseInput(); }
    public void update(float dt) {
        accumulator+=Math.min(.1f,Math.max(0,dt));
        while(accumulator>=1f/120) { step(1f/120); accumulator-=1f/120; }
    }
    private void step(float dt) {
        if(state==State.PAUSED||state==State.TITLE||state==State.OVER) return;
        elapsed+=dt;
        for(Platform p:platforms) p.bump=Math.max(0,p.bump-dt);
        for(int i=sparks.size()-1;i>=0;i--) {
            Spark s=sparks.get(i); s.life-=dt; s.x+=s.vx*dt; s.y+=s.vy*dt; s.vy+=500*dt;
            if(s.life<=0) sparks.remove(i);
        }
        if(state==State.DYING||state==State.CLEAR) {
            timer-=dt;
            if(state==State.DYING) { y+=vy*dt; vy+=900*dt; }
            if(timer<=0) {
                if(state==State.CLEAR) { level++; setup(); state=State.PLAYING; }
                else if(lives<=0) state=State.OVER;
                else { respawn(); state=State.PLAYING; }
            }
            return;
        }
        invincible=Math.max(0,invincible-dt);
        float target=movement*180,accel=grounded?1050:650;
        vx+=Math.max(-accel*dt,Math.min(accel*dt,target-vx));
        if(jumpQueued&&grounded) { vy=-510; grounded=false; soundEvent=1; }
        jumpQueued=false;
        if(!jumpHeld&&vy<-180) vy+=1350*dt;
        x=wrap(x+vx*dt,PW);
        float oldY=y;
        vy+=1050*dt; y+=vy*dt;
        if(vy<0) {
            for(Platform p:platforms) if(overlap(x,PW,p.x,p.w)&&oldY>=p.y+12&&y<p.y+12) {
                y=p.y+12; vy=45; bump(p,x+PW/2); break;
            }
            if(pow>0&&overlap(x,PW,295,50)&&oldY>=424&&y<424) { y=424; vy=45; hitPow(); }
        }
        grounded=false;
        if(vy>=0) {
            for(Platform p:platforms) if(overlap(x,PW,p.x,p.w)&&oldY+PH<=p.y+.1f&&y+PH>=p.y) {
                y=p.y-PH; vy=0; grounded=true; break;
            }
            if(pow>0&&overlap(x,PW,295,50)&&oldY+PH<=400+.1f&&y+PH>=400) { y=400-PH; vy=0; grounded=true; }
            if(y+PH>=460) { y=460-PH; vy=0; grounded=true; }
        }
        if(spawned<total) {
            spawnTimer-=dt;
            if(spawnTimer<=0) {
                boolean left=spawned%2==0;
                enemies.add(new Enemy(left?40:574,145,left?speed():-speed(),level>=2&&spawned%3==2?1:0));
                spawned++; spawnTimer=Math.max(1.2f,3-level*.13f);
            }
        }
        for(int i=enemies.size()-1;i>=0;i--) {
            Enemy e=enemies.get(i); e.age+=dt;
            if(e.flipped>0) {
                e.flipped-=dt;
                if(e.flipped<=0) { e.vx=(e.vx<0?-1:1)*(speed()+30); burst(e.x+13,e.y,0xffff766b); }
            }
            float ey=e.y;
            e.x=wrap(e.x+(e.flipped>0?0:e.vx)*dt,EW);
            e.vy+=1050*dt; e.y+=e.vy*dt; e.grounded=false;
            if(e.vy>=0) {
                for(Platform p:platforms) if(overlap(e.x,EW,p.x,p.w)&&ey+EH<=p.y+.1f&&e.y+EH>=p.y) {
                    e.y=p.y-EH; e.vy=0; e.grounded=true; break;
                }
                if(e.y+EH>=460) { e.y=460-EH; e.vy=0; e.grounded=true; }
            }
            // Bottom pipes return surviving enemies to the top of the arena.
            if(e.grounded&&e.y>430&&e.flipped<=0&&(e.x<42||e.x>572)) {
                boolean left=e.x<42; e.x=left?40:574; e.y=145; e.vy=0; e.vx=left?speed():-speed();
            }
            if(overlap(x,PW,e.x,EW)&&overlap(y,PH,e.y,EH)) {
                if(e.flipped>0) { enemies.remove(i); killed++; addScore(800); burst(e.x+13,e.y+11,0xffffc75b); soundEvent=3; }
                else if(invincible<=0) { die(); return; }
            }
        }
        // A periodic fireball encourages movement; the first stage remains an introduction.
        if(level>=2) {
            if(fireX<-30&&elapsed%14<dt) { fireX=660; fireY=230+random.nextInt(160); }
            if(fireX>=-30) {
                fireX-=125*dt;
                float fy=fireY+(float)Math.sin(elapsed*3)*20;
                if(invincible<=0&&overlap(x,PW,fireX-9,18)&&overlap(y,PH,fy-9,18)) { die(); return; }
            }
        }
        if(killed==total) { state=State.CLEAR; timer=2.4f; addScore(1000*level); releaseInput(); soundEvent=5; }
    }
    private float speed() { return Math.min(130,65+level*6); }
    private void bump(Platform p,float center) {
        p.bump=.24f; soundEvent=2;
        for(Enemy e:enemies) if(Math.abs(e.y+EH-p.y)<5&&Math.abs(e.x+EW/2-center)<52) flip(e);
        burst(center,p.y,0xff73cfff);
    }
    private void flip(Enemy e) { e.flipped=e.flipped>0?0:Math.max(3,7-level*.25f); e.vy=-150; e.grounded=false; soundEvent=2; }
    private void hitPow() {
        pow--; soundEvent=2;
        for(Enemy e:enemies) if(e.grounded) flip(e);
        for(Platform p:platforms) p.bump=.3f;
        burst(320,400,0xff73cfff);
    }
    private void die() { lives--; state=State.DYING; timer=1.6f; vy=-300; releaseInput(); soundEvent=4; }
    private void addScore(int points) {
        score+=points; high=Math.max(high,score);
        if(score>=20000&&!extraLife) { lives++; extraLife=true; }
    }
    private void burst(float x,float y,int color) {
        for(int i=0;i<10;i++) sparks.add(new Spark(x,y,random.nextFloat()*180-90,-80-random.nextFloat()*170,color));
    }
    private static boolean overlap(float a,float aw,float b,float bw) { return a<b+bw&&a+aw>b; }
    private static float wrap(float a,float width) { if(a<-width)return W; if(a>W)return -width; return a; }
}
