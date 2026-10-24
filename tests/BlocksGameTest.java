package com.ab25cq.games.blocks;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;

public final class BlocksGameTest {
    static int checks;
    static void check(boolean condition,String message) { checks++;if(!condition)throw new AssertionError(message); }
    static void ticks(Game g,int n) { for(int i=0;i<n;i++)g.update(1f/120); }
    static Game fresh() { Game g=new Game();g.start();return g; }
    static void empty(Game g) { for(int[] row:g.board)Arrays.fill(row,0); }
    static int blocks(Game g) { int n=0;for(int[] row:g.board)for(int v:row)if(v!=0)n++;return n; }
    static void single(Game g) {
        empty(g);for(int x=0;x<6;x++)g.board[21][x]=1;
        g.piece=Game.I;g.rotation=0;g.x=6;g.y=20;
    }
    public static void main(String[] args) {
        Game g=new Game();int y=g.y;ticks(g,200);check(g.state==Game.State.TITLE&&g.y==y,"title frozen");
        g.start();check(g.state==Game.State.PLAYING&&g.level==1&&g.score==0,"start");
        for(int type=0;type<7;type++)for(int rotation=0;rotation<4;rotation++) {
            HashSet<String> cells=new HashSet<>();
            for(int i=0;i<4;i++)cells.add(Game.cellX(type,rotation,i)+","+Game.cellY(type,rotation,i));
            check(cells.size()==4,"each orientation has four distinct cells");
        }
        g=fresh();
        for(int bag=0;bag<12;bag++) {
            HashSet<Integer> seen=new HashSet<>();
            for(int i=0;i<7;i++) { seen.add(g.piece);empty(g);g.hardDrop(); }
            check(seen.size()==7,"each seven-piece bag contains every shape");
        }
        g=fresh();g.piece=Game.T;g.x=3;g.y=6;
        for(int i=0;i<4;i++)check(g.rotate(1),"center rotation succeeds");
        check(g.rotation==0&&g.x==3&&g.y==6,"four rotations preserve position and shape");
        g.piece=Game.I;g.rotation=1;g.x=-2;g.y=5;
        check(g.fits(g.piece,g.rotation,g.x,g.y),"vertical piece fits beside wall");
        check(g.rotate(1)&&g.fits(g.piece,g.rotation,g.x,g.y)&&g.x>=0,"wall kick keeps piece inside");
        g=fresh();g.piece=Game.T;g.rotation=0;g.x=3;g.y=20;
        check(g.rotate(1)&&g.y<20&&g.fits(g.piece,g.rotation,g.x,g.y),"floor kick");
        g=fresh();g.piece=Game.T;g.x=3;g.y=6;
        for(int[] row:g.board)Arrays.fill(row,7);
        for(int i=0;i<4;i++)g.board[g.y+Game.cellY(g.piece,0,i)][g.x+Game.cellX(g.piece,0,i)]=0;
        check(!g.rotate(1)&&g.rotation==0,"rotation cannot overlap settled blocks");
        g=fresh();g.move(-1);ticks(g,150);check(!g.fits(g.piece,g.rotation,g.x-1,g.y),"held left reaches wall");
        g.move(0);int x=g.x;ticks(g,20);check(g.x==x,"release stops repeat");
        g=fresh();int first=g.piece,next=g.preview()[0];g.hold();
        check(g.held==first&&g.piece==next&&!g.canHold,"hold swaps with next");int p=g.piece;g.hold();check(g.piece==p&&g.held==first,"hold once per piece");
        g.hardDrop();check(g.canHold,"locking restores hold");p=g.piece;g.hold();check(g.piece==first&&g.held==p,"existing hold swaps without consuming queue");
        g=fresh();g.piece=Game.O;g.x=3;g.y=1;int ghost=g.ghostY();g.hardDrop();
        check(ghost==20&&blocks(g)==4&&g.pieces==1&&g.score==38,"ghost matches hard drop and drop points");
        g=fresh();g.piece=Game.O;g.x=3;g.y=20;ticks(g,30);check(g.pieces==0,"lock delay allows adjustment");ticks(g,26);check(g.pieces==1,"grounded piece locks");
        g=fresh();g.piece=Game.O;g.x=3;g.y=20;
        for(int i=0;i<12;i++) { ticks(g,10);g.shift(i%2==0?1:-1); }
        check(g.lockResets==12,"lock reset limit");ticks(g,30);float lock=g.lockTime;g.shift(1);
        check(g.lockTime>=lock,"extra movement cannot reset lock forever");ticks(g,30);check(g.pieces==1,"eventual locking after reset limit");
        g=fresh();single(g);g.hardDrop();check(g.state==Game.State.CLEAR&&g.lastClear==1,"single line marked");ticks(g,40);
        check(g.lines==1&&g.score==100&&blocks(g)==0,"single clear compacts and scores");
        single(g);g.hardDrop();ticks(g,40);check(g.score==250&&g.combo==1,"consecutive clear combo");
        g=fresh();
        for(int row=18;row<22;row++) { Arrays.fill(g.board[row],1);g.board[row][5]=0; }
        g.piece=Game.I;g.rotation=1;g.x=3;g.y=18;g.hardDrop();check(g.lastClear==4,"four-line clear");ticks(g,40);
        check(g.lines==4&&g.score==800&&blocks(g)==0,"four-line clear score");
        g=fresh();g.lines=9;single(g);g.hardDrop();ticks(g,40);check(g.level==2&&g.lines==10,"ten lines raises level");
        g=fresh();g.piece=Game.O;g.y=8;g.board[1][4]=7;g.hardDrop();check(g.state==Game.State.OVER,"hidden stack ends run");g.action();check(g.state==Game.State.PLAYING&&blocks(g)==0,"restart clears board");
        g=fresh();g.softDrop(true);ticks(g,60);check(g.y>8&&g.score>0,"soft drop speeds fall and scores");
        g=fresh();g.move(1);g.softDrop(true);g.pause();x=g.x;y=g.y;ticks(g,200);check(g.x==x&&g.y==y,"pause freezes physics");
        g.action();ticks(g,10);check(g.x==x&&g.y==y,"resume clears held controls");
        g=fresh();single(g);g.hardDrop();g.pause();ticks(g,100);check(g.lines==0,"pause freezes pending clear");g.action();ticks(g,40);check(g.lines==1,"pending clear resumes");
        Random random=new Random(259);g=fresh();
        for(int frame=0;frame<100000;frame++) {
            if(g.state==Game.State.OVER)g.action();
            if(frame%7==0) {
                switch(random.nextInt(7)) { case 0->g.move(-1);case 1->g.move(1);case 2->g.move(0);case 3->g.rotate(1);case 4->g.rotate(-1);case 5->g.hardDrop();case 6->g.hold(); }
            }
            g.update(1f/120);
            check(g.score>=0&&g.high>=g.score&&g.level==1+g.lines/10,"score and level valid");
            if(g.state==Game.State.PLAYING)check(g.fits(g.piece,g.rotation,g.x,g.y)&&g.ghostY()>=g.y,"active piece and ghost valid");
            for(int[] row:g.board)for(int value:row)check(value>=0&&value<=7,"settled block valid");
        }
        System.out.println("PASS: falling blocks "+checks+" checks (including 100,000 frames)");
    }
}
