package com.ab25cq.games.maze;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

/** Platform independent simulation. All time is measured in seconds. */
public final class Game {
    public static final int RIGHT=0, DOWN=1, LEFT=2, UP=3, NONE=-1;
    public static final int[] DX={1,0,-1,0}, DY={0,1,0,-1};
    public static final String[] MAP={
        "#####################",
        "#o........#........o#",
        "#.##.####.#.####.##.#",
        "#...................#",
        "#.##.#.#######.#.##.#",
        "#....#....#....#....#",
        "####.#### # ####.####",
        "####.#         #.####",
        "####.# ### ### #.####",
        "     . #     # .     ",
        "####.# #     # #.####",
        "####.# ####### #.####",
        "####.#         #.####",
        "####.# ####### #.####",
        "#.........#.........#",
        "#.##.####.#.####.##.#",
        "#o.#...... ......#.o#",
        "##.#.#.#######.#.#.##",
        "#....#....#....#....#",
        "#.#######.#.#######.#",
        "#...................#",
        "#####################"
    };
    public static final int W=21, H=MAP.length;
    public enum State { TITLE, READY, PLAYING, PAUSED, DYING, CLEAR, OVER }
    public static final class Actor {
        public int x,y,dir=NONE; public float progress; public float wait;
        void reset(int x,int y) { this.x=x; this.y=y; dir=NONE; progress=0; }
        public float screenX() { return x+(dir<0?0:DX[dir]*progress); }
        public float screenY() { return y+(dir<0?0:DY[dir]*progress); }
    }
    public final Actor player=new Actor();
    public final Actor[] ghosts={new Actor(),new Actor(),new Actor(),new Actor()};
    public final int[][] pellets=new int[H][W];
    public State state=State.TITLE;
    public int score, high, lives=3, level=1, remaining, wanted=LEFT, chain;
    public float power, timer, elapsed;
    public int soundEvent;
    private final Random random=new Random(42);
    private final int[][] distances=new int[H][W];
    public Game() { loadMaze(); resetActors(); }
    public void start() { score=0; lives=3; level=1; elapsed=0; loadMaze(); ready(); }
    private void loadMaze() {
        remaining=0;
        for(int y=0;y<H;y++) for(int x=0;x<W;x++) {
            char c=MAP[y].charAt(x); pellets[y][x]=c=='.'?1:c=='o'?2:0;
            if(pellets[y][x]>0) remaining++;
        }
    }
    private void resetActors() {
        player.reset(10,16); wanted=LEFT; power=0; chain=0;
        for(int i=0;i<4;i++) { ghosts[i].reset(9+i%3,9); ghosts[i].wait=1+i*1.8f; }
    }
    private void ready() { resetActors(); timer=1.5f; state=State.READY; }
    public boolean wall(int x,int y) {
        if(y<0||y>=H) return true;
        if(x<0||x>=W) return y!=9;
        return MAP[y].charAt(x)=='#';
    }
    private boolean open(Actor a,int d) { return d>=0&&!wall(a.x+DX[d],a.y+DY[d]); }
    public void direction(int d) { if(d>=0&&d<4) wanted=d; }
    public void action() {
        if(state==State.TITLE||state==State.OVER) start();
        else if(state==State.PAUSED) state=State.PLAYING;
        else if(state==State.PLAYING) state=State.PAUSED;
    }
    public void pause() { if(state==State.PLAYING) state=State.PAUSED; }
    public void update(float dt) {
        dt=Math.min(dt,0.05f); soundEvent=0;
        if(state==State.TITLE||state==State.PAUSED||state==State.OVER) return;
        if(state!=State.PLAYING) {
            timer-=dt;
            if(timer<=0) {
                if(state==State.CLEAR) { level++; loadMaze(); ready(); }
                else if(state==State.DYING) { if(lives<=0) state=State.OVER; else ready(); }
                else state=State.PLAYING;
            }
            return;
        }
        elapsed+=dt; power=Math.max(0,power-dt);
        move(player,dt*(6.1f+Math.min(level-1,8)*0.18f),-1);
        eat();
        if(state!=State.PLAYING) return;
        for(int i=0;i<4;i++) {
            Actor g=ghosts[i];
            if(g.wait>0) { g.wait-=dt; continue; }
            move(g,dt*(power>0?3.5f:5.0f+Math.min(level-1,10)*0.20f),i);
            float dx=Math.abs(player.screenX()-g.screenX()); dx=Math.min(dx,W-dx);
            float dy=player.screenY()-g.screenY();
            if(dx*dx+dy*dy<0.52f) {
                if(power>0) { addScore(200<<Math.min(chain++,3)); g.reset(10,9); g.wait=2; soundEvent=3; }
                else { lives--; state=State.DYING; timer=1.25f; soundEvent=4; return; }
            }
        }
    }
    private void move(Actor a,float distance,int ghost) {
        while(distance>0) {
            if(a.progress==0) {
                if(ghost<0) { eat(); if(state!=State.PLAYING) return; if(open(a,wanted)) a.dir=wanted; }
                else a.dir=choose(a,ghost);
                if(!open(a,a.dir)) { a.dir=NONE; return; }
            }
            float step=Math.min(distance,1-a.progress);
            a.progress+=step; distance-=step;
            if(a.progress>=0.99999f) {
                a.x=(a.x+DX[a.dir]+W)%W; a.y+=DY[a.dir]; a.progress=0;
            }
        }
    }
    private void eat() {
        if(player.progress>0.18f) return;
        int p=pellets[player.y][player.x];
        if(p==0) return;
        pellets[player.y][player.x]=0; remaining--; addScore(p==2?50:10); soundEvent=1;
        if(p==2) { power=Math.max(3,8-level*0.4f); chain=0; soundEvent=2; }
        if(remaining==0) { state=State.CLEAR; timer=2; soundEvent=5; }
    }
    private void addScore(int value) {
        int before=score; score+=value; high=Math.max(high,score);
        if(before<10000&&score>=10000) lives++;
    }
    private int choose(Actor g,int id) {
        int tx=player.x,ty=player.y;
        // Scatter periodically, then chase using four distinct personalities.
        if(((int)elapsed%27)<6) { tx=(id%2==0?1:W-2); ty=(id<2?1:H-2); }
        else if(id==1&&player.dir>=0) { tx+=DX[player.dir]*3; ty+=DY[player.dir]*3; }
        else if(id==2) { tx+=player.x-ghosts[0].x; ty+=player.y-ghosts[0].y; }
        else if(id==3&&Math.abs(g.x-player.x)+Math.abs(g.y-player.y)<6) { tx=1; ty=H-2; }
        tx=Math.max(0,Math.min(W-1,tx)); ty=Math.max(0,Math.min(H-1,ty));
        if(wall(tx,ty)) { tx=player.x; ty=player.y; }
        bfs(tx,ty);
        int best=NONE; float value=Float.MAX_VALUE;
        int reverse=g.dir<0?NONE:(g.dir+2)%4;
        for(int d=0;d<4;d++) {
            if(!open(g,d)||d==reverse) continue;
            int nx=(g.x+DX[d]+W)%W,ny=g.y+DY[d];
            float v=distances[ny][nx];
            if(power>0) v=-v+random.nextFloat()*5;
            if(v<value) { value=v; best=d; }
        }
        return best==NONE&&open(g,reverse)?reverse:best;
    }
    private void bfs(int x,int y) {
        for(int[] row:distances) Arrays.fill(row,999);
        ArrayDeque<Integer> q=new ArrayDeque<>(); distances[y][x]=0; q.add(y*W+x);
        while(!q.isEmpty()) {
            int n=q.remove(),cx=n%W,cy=n/W;
            for(int d=0;d<4;d++) {
                int nx=(cx+DX[d]+W)%W,ny=cy+DY[d];
                if(wall(cx+DX[d],ny)||distances[ny][nx]!=999) continue;
                distances[ny][nx]=distances[cy][cx]+1; q.add(ny*W+nx);
            }
        }
    }
}
