package com.ab25cq.games.blocks;

import java.util.ArrayDeque;
import java.util.Random;

/** Ten-column falling-block puzzle with a seven-piece bag and delayed locking. */
public final class Game {
    public static final int W=10,H=22,HIDDEN=2;
    public static final int I=0,O=1,T=2,J=3,L=4,S=5,Z=6;
    private static final int[][][] SHAPES={
        {{0,1},{1,1},{2,1},{3,1}},{{1,0},{2,0},{1,1},{2,1}},
        {{1,0},{0,1},{1,1},{2,1}},{{0,0},{0,1},{1,1},{2,1}},
        {{2,0},{0,1},{1,1},{2,1}},{{1,0},{2,0},{0,1},{1,1}},{{0,0},{1,0},{1,1},{2,1}}
    };
    private static final int[][] KICKS={{0,0},{-1,0},{1,0},{-2,0},{2,0},{0,-1},{-1,-1},{1,-1},{0,-2}};
    public enum State { TITLE,PLAYING,PAUSED,CLEAR,OVER }
    public final int[][] board=new int[H][W];
    public final boolean[] clearing=new boolean[H];
    public State state=State.TITLE;
    public int piece,x=3,y=1,rotation,held=-1,score,high,lines,level=1,pieces,combo=-1,lastClear,soundEvent,lockResets;
    public boolean canHold=true;
    public float lockTime,clearTime,elapsed;
    private State pausedState=State.PLAYING;
    private final ArrayDeque<Integer> queue=new ArrayDeque<>();
    private final Random random=new Random(211);
    private int moveDirection;
    private boolean soft;
    private float accumulator,gravityTime,repeatTime;
    public Game() { fillQueue();spawnNext(); }
    public static int cellX(int type,int turn,int index) { return coordinate(type,turn,index,true); }
    public static int cellY(int type,int turn,int index) { return coordinate(type,turn,index,false); }
    private static int coordinate(int type,int turn,int index,boolean horizontal) {
        int x=SHAPES[type][index][0],y=SHAPES[type][index][1];
        if(type!=O)for(int i=0;i<(turn&3);i++) { int old=x;x=(type==I?3:2)-y;y=old; }
        return horizontal?x:y;
    }
    private void fillQueue() {
        if(queue.size()>=7)return;
        int[] bag={0,1,2,3,4,5,6};
        for(int i=bag.length-1;i>0;i--) { int j=random.nextInt(i+1),p=bag[i];bag[i]=bag[j];bag[j]=p; }
        for(int p:bag)queue.add(p);
    }
    public int[] preview() {
        int[] result=new int[3];int i=0;
        for(int p:queue) { result[i++]=p;if(i==3)break; }
        return result;
    }
    private void spawnNext() { fillQueue();spawn(queue.remove());canHold=true;fillQueue(); }
    private void spawn(int type) {
        piece=type;x=3;y=1;rotation=0;lockTime=gravityTime=0;lockResets=0;
        if(!fits(piece,rotation,x,y))end();
    }
    public void start() {
        for(int[] row:board)java.util.Arrays.fill(row,0);
        java.util.Arrays.fill(clearing,false);queue.clear();held=-1;score=lines=pieces=lastClear=0;level=1;combo=-1;elapsed=0;
        releaseInput();state=State.PLAYING;spawnNext();
    }
    public void action() {
        if(state==State.TITLE||state==State.OVER)start();
        else if(state==State.PAUSED) { state=pausedState;releaseInput(); }
        else pause();
    }
    public void pause() {
        if(state==State.PLAYING||state==State.CLEAR) { pausedState=state;state=State.PAUSED; }
        releaseInput();
    }
    public void releaseInput() { moveDirection=0;soft=false;repeatTime=0; }
    public void move(int direction) {
        direction=Integer.compare(direction,0);
        if(direction!=moveDirection) {
            moveDirection=direction;repeatTime=.17f;
            if(direction!=0)shift(direction);
        }
    }
    public void softDrop(boolean pressed) { soft=pressed; }
    public boolean fits(int type,int turn,int px,int py) {
        for(int i=0;i<4;i++) {
            int xx=px+cellX(type,turn,i),yy=py+cellY(type,turn,i);
            if(xx<0||xx>=W||yy>=H||(yy>=0&&board[yy][xx]!=0))return false;
        }
        return true;
    }
    private void resetLock(boolean grounded) { if(grounded&&lockResets<12) { lockTime=0;lockResets++; } }
    public boolean shift(int dx) {
        if(state!=State.PLAYING||dx==0)return false;
        dx=Integer.compare(dx,0);boolean grounded=!fits(piece,rotation,x,y+1);
        if(!fits(piece,rotation,x+dx,y))return false;
        x+=dx;resetLock(grounded);soundEvent=1;return true;
    }
    public boolean rotate(int direction) {
        if(state!=State.PLAYING||direction==0)return false;
        int next=(rotation+(direction>0?1:3))&3;boolean grounded=!fits(piece,rotation,x,y+1);
        for(int[] kick:KICKS)if(fits(piece,next,x+kick[0],y+kick[1])) {
            x+=kick[0];y+=kick[1];rotation=next;resetLock(grounded);soundEvent=1;return true;
        }
        return false;
    }
    public void hold() {
        if(state!=State.PLAYING||!canHold)return;
        int old=held;held=piece;if(old<0)spawnNext();else spawn(old);
        canHold=false;soundEvent=5;
    }
    public int ghostY() { int row=y;while(fits(piece,rotation,x,row+1))row++;return row; }
    public boolean softStep() {
        if(state!=State.PLAYING||!fits(piece,rotation,x,y+1))return false;
        y++;addScore(1);gravityTime=0;return true;
    }
    public void hardDrop() {
        if(state!=State.PLAYING)return;
        int drop=ghostY();addScore((drop-y)*2);y=drop;lock();
    }
    private void lock() {
        for(int i=0;i<4;i++)if(y+cellY(piece,rotation,i)<0) { end();return; }
        for(int i=0;i<4;i++)board[y+cellY(piece,rotation,i)][x+cellX(piece,rotation,i)]=piece+1;
        pieces++;lastClear=0;
        for(int row=0;row<H;row++) {
            boolean full=true;for(int value:board[row])if(value==0)full=false;
            clearing[row]=full;if(full)lastClear++;
        }
        if(lastClear>0) { state=State.CLEAR;clearTime=.28f;soundEvent=3; }
        else { combo=-1;soundEvent=2;finishLock(); }
    }
    private void finishLock() {
        for(int row=0;row<HIDDEN;row++)for(int value:board[row])if(value!=0) { end();return; }
        spawnNext();
    }
    private void resolveClear() {
        int dest=H-1;
        for(int row=H-1;row>=0;row--)if(!clearing[row]) {
            if(dest!=row)System.arraycopy(board[row],0,board[dest],0,W);dest--;
        }
        while(dest>=0)java.util.Arrays.fill(board[dest--],0);
        java.util.Arrays.fill(clearing,false);
        combo++;addScore(new int[]{0,100,300,500,800}[lastClear]*level+50*Math.max(0,combo)*level);
        lines+=lastClear;level=1+lines/10;state=State.PLAYING;finishLock();
    }
    private void addScore(int points) { score+=points;high=Math.max(high,score); }
    private void end() { state=State.OVER;releaseInput();soundEvent=4; }
    public void update(float dt) {
        accumulator+=Math.min(.1f,Math.max(0,dt));
        while(accumulator>=1f/120) { step(1f/120);accumulator-=1f/120; }
    }
    private void step(float dt) {
        if(state==State.TITLE||state==State.PAUSED||state==State.OVER)return;
        elapsed+=dt;
        if(state==State.CLEAR) { clearTime-=dt;if(clearTime<=0)resolveClear();return; }
        if(moveDirection!=0) {
            repeatTime-=dt;
            if(repeatTime<=0) { shift(moveDirection);repeatTime=.055f; }
        }
        float interval=soft?.035f:Math.max(.055f,.8f*(float)Math.pow(.8,level-1));
        gravityTime+=dt;
        while(gravityTime>=interval&&state==State.PLAYING) {
            gravityTime-=interval;
            if(fits(piece,rotation,x,y+1)) { y++;if(soft)addScore(1); }
            else break;
        }
        if(!fits(piece,rotation,x,y+1)) { lockTime+=dt;if(lockTime>=.45f)lock(); }
        else lockTime=0;
    }
}
