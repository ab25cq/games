package com.ab25cq.games.tank;

import java.util.ArrayList;
import java.util.Random;

/** Fixed 120 Hz tank simulation. Position fields are tank centers in a 416 x 416 arena. */
public final class Game {
    public static final int N=26,TILE=16,SIZE=416,HALF=12;
    public static final int NONE=-1,UP=0,RIGHT=1,DOWN=2,LEFT=3;
    public static final int EMPTY=0,BRICK=1,STEEL=2,WATER=3,FOREST=4;
    public static final int[] DX={0,1,0,-1},DY={-1,0,1,0};
    private static final String[] MAP={
        ".............", ".B.B.B.B.B.B.", ".B.B.S.B.B.B.", ".............",
        ".BB.WW.WW.BB.", "....WW.WW....", ".S........S..", "..BB.FFF.BB..",
        ".....FFF.....", ".B.B.B.B.B.B.", ".............", "..BB.BBB.BB..", ".....B.B....."
    };
    public enum State { TITLE,PLAYING,PAUSED,CLEAR,OVER }
    public static final class Tank {
        public float x,y,cooldown,turn,spawn;
        public int dir=DOWN,hp=1,kind;
        public Tank(float x,float y,int kind) { this.x=x;this.y=y;this.kind=kind;hp=kind==2?2:1; }
    }
    public static final class Bullet {
        public float x,y;
        public final int dir;
        public final boolean friendly,strong;
        public boolean alive=true;
        public Bullet(float x,float y,int dir,boolean friendly,boolean strong) {
            this.x=x;this.y=y;this.dir=dir;this.friendly=friendly;this.strong=strong;
        }
    }
    public static final class Blast {
        public float x,y,time=.5f;
        public final boolean big;
        Blast(float x,float y,boolean big) { this.x=x;this.y=y;this.big=big; }
    }
    public static final class Item {
        public float x,y,time=14;
        public final int kind;
        public Item(float x,float y,int kind) { this.x=x;this.y=y;this.kind=kind; }
    }
    public final int[][] tiles=new int[N][N];
    public final Tank player=new Tank(144,400,0);
    public final ArrayList<Tank> enemies=new ArrayList<>();
    public final ArrayList<Bullet> bullets=new ArrayList<>();
    public final ArrayList<Blast> blasts=new ArrayList<>();
    public final ArrayList<Item> items=new ArrayList<>();
    public State state=State.TITLE;
    public int score,high,lives=3,level=1,killed,spawned,total=12,soundEvent;
    public boolean baseAlive=true,playerAlive=true;
    public float shield=3,rapid,respawn,spawnTimer=1,clearTimer,elapsed;
    public String overReason="";
    private int direction=NONE;
    private boolean firing,extraLife,shotQueued;
    private float accumulator;
    private final Random random=new Random(71);
    public Game() { loadMap();player.dir=UP; }
    public void move(int dir) { direction=dir>=UP&&dir<=LEFT?dir:NONE; }
    public void shoot(boolean pressed) { firing=pressed; }
    public void requestShot() { if(state==State.PLAYING&&playerAlive)shotQueued=true; }
    public void releaseInput() { direction=NONE;firing=shotQueued=false; }
    public void action() {
        if(state==State.TITLE||state==State.OVER)start();
        else if(state==State.PAUSED) { releaseInput();state=State.PLAYING; }
        else if(state==State.PLAYING)pause();
    }
    public void pause() { if(state==State.PLAYING)state=State.PAUSED;releaseInput(); }
    public void start() { level=1;score=0;lives=3;extraLife=false;elapsed=0;setup();state=State.PLAYING; }
    private void setup() {
        loadMap();enemies.clear();bullets.clear();blasts.clear();items.clear();
        killed=spawned=0;total=10+Math.min(16,level*2);baseAlive=true;rapid=0;spawnTimer=1;overReason="";
        respawnPlayer();releaseInput();
    }
    private void loadMap() {
        for(int y=0;y<N;y++)for(int x=0;x<N;x++) {
            char c=MAP[y/2].charAt(x/2);
            tiles[y][x]=switch(c) { case 'B'->BRICK;case 'S'->STEEL;case 'W'->WATER;case 'F'->FOREST;default->EMPTY; };
        }
    }
    private void respawnPlayer() {
        player.x=144;player.y=400;player.dir=UP;player.cooldown=0;playerAlive=true;respawn=0;shield=3;releaseInput();
    }
    public void update(float dt) {
        accumulator+=Math.min(.1f,Math.max(0,dt));
        while(accumulator>=1f/120) { step(1f/120);accumulator-=1f/120; }
    }
    private void step(float dt) {
        if(state==State.TITLE||state==State.PAUSED||state==State.OVER)return;
        elapsed+=dt;
        for(Blast b:blasts)b.time-=dt;
        blasts.removeIf(b->b.time<=0);
        if(state==State.CLEAR) {
            clearTimer-=dt;
            if(clearTimer<=0) { level++;setup();state=State.PLAYING; }
            return;
        }
        shield=Math.max(0,shield-dt);rapid=Math.max(0,rapid-dt);
        if(!playerAlive) {
            respawn-=dt;
            if(respawn<=0) {
                if(free(144,400,null))respawnPlayer();
                else respawn=.15f;
            }
        } else {
            player.cooldown=Math.max(0,player.cooldown-dt);
            if(direction!=NONE) { steer(player,direction);moveTank(player,84*dt); }
            if((firing||shotQueued)&&player.cooldown<=0&&friendlyBullets()<(rapid>0?3:2)) {
                fire(player,true);shotQueued=false;player.cooldown=rapid>0?.16f:.38f;soundEvent=1;
            }
        }
        if(spawned<total&&enemies.size()<(level>=4?4:3)) {
            spawnTimer-=dt;
            if(spawnTimer<=0) {
                boolean made=false;
                for(int j=0;j<3;j++) {
                    int lane=(spawned+j)%3;float x=lane==0?16:lane==1?208:400;
                    if(free(x,16,null)&&(!playerAlive||!near(player.x,player.y,x,16,HALF*2))) {
                        int kind=level>=2&&spawned%4==3?2:spawned%3==2?1:0;
                        Tank e=new Tank(x,16,kind);e.spawn=1;e.cooldown=1.2f;enemies.add(e);spawned++;made=true;break;
                    }
                }
                spawnTimer=made?Math.max(.9f,2.3f-level*.1f):.2f;
            }
        }
        for(Tank e:enemies) {
            if(e.spawn>0) { e.spawn-=dt;continue; }
            e.cooldown-=dt;e.turn-=dt;
            if(e.turn<=0) {
                int r=random.nextInt(10);
                steer(e,r<5?DOWN:r<7?(e.x<208?RIGHT:LEFT):random.nextInt(4));
                e.turn=.65f+random.nextFloat()*1.1f;
            }
            if(!moveTank(e,(e.kind==1?66:43+Math.min(16,level*2))*dt)) {
                e.turn=Math.min(e.turn,.22f);
                // Keep shooting at a blocked brick lane before turning away.
                if(e.cooldown<=0) { fire(e,false);e.cooldown=.8f+random.nextFloat(); }
            } else if(e.cooldown<=0) {
                fire(e,false);e.cooldown=Math.max(.65f,1.7f-level*.04f)+random.nextFloat()*.8f;
            }
        }
        for(Bullet b:bullets) {
            if(!b.alive)continue;
            float speed=b.friendly?285:180+Math.min(60,level*4);
            b.x+=DX[b.dir]*speed*dt;b.y+=DY[b.dir]*speed*dt;
            if(b.x<0||b.y<0||b.x>SIZE||b.y>SIZE) { b.alive=false;continue; }
            if(hitTiles(b)) { b.alive=false;blasts.add(new Blast(b.x,b.y,false));continue; }
            if(baseAlive&&b.x>=192&&b.x<=224&&b.y>=384) {
                baseAlive=false;b.alive=false;blasts.add(new Blast(208,400,true));gameOver("BASE DESTROYED");break;
            }
            if(b.friendly) {
                for(int i=enemies.size()-1;i>=0;i--) {
                    Tank e=enemies.get(i);
                    if(e.spawn<=0&&near(b.x,b.y,e.x,e.y,HALF+2)) {
                        b.alive=false;e.hp--;blasts.add(new Blast(b.x,b.y,e.hp<=0));
                        if(e.hp<=0)kill(i,true);else soundEvent=2;
                        break;
                    }
                }
            } else if(playerAlive&&near(b.x,b.y,player.x,player.y,HALF+2)) {
                b.alive=false;
                if(shield<=0) {
                    blasts.add(new Blast(player.x,player.y,true));playerAlive=false;lives--;respawn=1.8f;
                    releaseInput();soundEvent=4;
                    if(lives<=0) { gameOver("NO TANKS LEFT");break; }
                }
            }
        }
        for(int i=0;i<bullets.size();i++) {
            Bullet a=bullets.get(i);if(!a.alive)continue;
            for(int j=i+1;j<bullets.size();j++) {
                Bullet b=bullets.get(j);
                if(b.alive&&a.friendly!=b.friendly&&near(a.x,a.y,b.x,b.y,6)) {
                    a.alive=b.alive=false;blasts.add(new Blast(a.x,a.y,false));break;
                }
            }
        }
        bullets.removeIf(b->!b.alive);
        for(int i=items.size()-1;i>=0;i--) {
            Item item=items.get(i);item.time-=dt;
            if(playerAlive&&near(item.x,item.y,player.x,player.y,22)) {
                if(item.kind==0)shield=10;
                else if(item.kind==1)rapid=12;
                else for(int j=enemies.size()-1;j>=0;j--)kill(j,false);
                addScore(300);soundEvent=5;items.remove(i);
            } else if(item.time<=0)items.remove(i);
        }
        if(state==State.PLAYING&&killed==total) {
            state=State.CLEAR;clearTimer=2.5f;addScore(level*500);releaseInput();soundEvent=5;
        }
    }
    private int friendlyBullets() { int n=0;for(Bullet b:bullets)if(b.friendly&&b.alive)n++;return n; }
    private void fire(Tank t,boolean friendly) {
        float distance=HALF+5;
        bullets.add(new Bullet(t.x+DX[t.dir]*distance,t.y+DY[t.dir]*distance,t.dir,friendly,friendly&&rapid>0));
    }
    private void steer(Tank t,int dir) {
        if(t.dir%2!=dir%2) {
            // Slight alignment on a corner makes narrow tile corridors usable with analog/touch input.
            if(dir%2==0) {
                float x=Math.round((t.x-16)/32)*32+16;
                if(Math.abs(x-t.x)<=10&&free(x,t.y,t))t.x=x;
            } else {
                float y=Math.round((t.y-16)/32)*32+16;
                if(Math.abs(y-t.y)<=10&&free(t.x,y,t))t.y=y;
            }
        }
        t.dir=dir;
    }
    private boolean moveTank(Tank t,float distance) {
        float x=t.x+DX[t.dir]*distance,y=t.y+DY[t.dir]*distance;
        if(free(x,y,t)) { t.x=x;t.y=y;return true; }
        return false;
    }
    private boolean free(float x,float y,Tank self) {
        if(x-HALF<0||y-HALF<0||x+HALF>SIZE||y+HALF>SIZE)return false;
        if(x+HALF>192&&x-HALF<224&&y+HALF>384)return false;
        int x0=(int)((x-HALF+.05f)/TILE),x1=(int)((x+HALF-.05f)/TILE);
        int y0=(int)((y-HALF+.05f)/TILE),y1=(int)((y+HALF-.05f)/TILE);
        for(int yy=y0;yy<=y1;yy++)for(int xx=x0;xx<=x1;xx++) {
            int tile=tiles[yy][xx];if(tile==BRICK||tile==STEEL||tile==WATER)return false;
        }
        if(self!=player&&playerAlive&&near(x,y,player.x,player.y,HALF*2-.1f))return false;
        for(Tank e:enemies)if(e!=self&&near(x,y,e.x,e.y,HALF*2-.1f))return false;
        return true;
    }
    private boolean hitTiles(Bullet b) {
        int x0=Math.max(0,(int)((b.x-2)/TILE)),x1=Math.min(N-1,(int)((b.x+2)/TILE));
        int y0=Math.max(0,(int)((b.y-2)/TILE)),y1=Math.min(N-1,(int)((b.y+2)/TILE));
        boolean hit=false;
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++) {
            int tile=tiles[y][x];
            if(tile==BRICK||(tile==STEEL&&b.strong)) { tiles[y][x]=EMPTY;hit=true;soundEvent=2; }
            else if(tile==STEEL)hit=true;
        }
        return hit;
    }
    private void kill(int index,boolean drop) {
        Tank e=enemies.remove(index);killed++;addScore((e.kind+1)*100);
        blasts.add(new Blast(e.x,e.y,true));soundEvent=3;
        if(drop&&killed%4==0)items.add(new Item(e.x,e.y,(killed/4-1)%3));
    }
    private void addScore(int amount) {
        score+=amount;high=Math.max(high,score);
        if(score>=5000&&!extraLife) { lives++;extraLife=true; }
    }
    private void gameOver(String reason) { overReason=reason;state=State.OVER;releaseInput();soundEvent=4; }
    private static boolean near(float x,float y,float ox,float oy,float range) {
        return Math.abs(x-ox)<range&&Math.abs(y-oy)<range;
    }
}
