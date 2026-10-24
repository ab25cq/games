package com.ab25cq.games.maze;

import java.util.ArrayDeque;

public final class MazeGameTest {
    private static int checks;
    private static void check(boolean condition,String message) {
        checks++; if(!condition) throw new AssertionError(message);
    }
    private static Game playing() {
        Game g=new Game(); g.start(); while(g.state==Game.State.READY) g.update(1f/60);
        check(g.state==Game.State.PLAYING,"ready transitions to playing");
        for(Game.Actor ghost:g.ghosts) ghost.wait=10000;
        return g;
    }
    private static void tick(Game g,int count) { for(int i=0;i<count;i++) g.update(1f/60); }
    public static void main(String[] args) {
        Game g=new Game();
        check(g.state==Game.State.TITLE,"initial title");
        boolean[][] seen=new boolean[Game.H][Game.W];
        ArrayDeque<Integer> q=new ArrayDeque<>(); q.add(16*Game.W+10); seen[16][10]=true;
        while(!q.isEmpty()) {
            int n=q.remove(),x=n%Game.W,y=n/Game.W;
            for(int d=0;d<4;d++) {
                int nx=(x+Game.DX[d]+Game.W)%Game.W,ny=y+Game.DY[d];
                if(g.wall(x+Game.DX[d],ny)||seen[ny][nx]) continue;
                seen[ny][nx]=true; q.add(ny*Game.W+nx);
            }
        }
        int dots=0;
        for(int y=0;y<Game.H;y++) {
            check(Game.MAP[y].length()==Game.W,"rectangular maze");
            for(int x=0;x<Game.W;x++) if(g.pellets[y][x]>0) { dots++; check(seen[y][x],"reachable pellet"); }
        }
        check(dots==g.remaining,"dot count");
        for(Game.Actor ghost:g.ghosts) check(seen[ghost.y][ghost.x],"ghost can exit house");
        g=playing(); g.player.reset(1,1); g.direction(Game.LEFT); tick(g,1);
        check(g.player.dir==Game.NONE&&g.player.x==1,"wall stops movement");
        check(g.power>0&&g.score==50,"power pellet and score");
        g=playing(); g.player.reset(1,3); g.direction(Game.RIGHT); tick(g,4); g.direction(Game.DOWN); tick(g,7);
        check(g.player.x==2&&g.player.dir==Game.RIGHT,"blocked turn preserves forward movement");
        tick(g,21); check(g.player.x==4&&g.player.dir==Game.DOWN,"buffered turn at next opening");
        g=playing(); g.player.reset(0,9); g.direction(Game.LEFT); tick(g,10);
        check(g.player.x==20,"left tunnel wraps");
        g=playing(); g.player.reset(20,9); g.direction(Game.RIGHT); tick(g,10);
        check(g.player.x==0,"right tunnel wraps");
        g=playing(); float x=g.player.screenX(); g.pause(); tick(g,60);
        check(g.state==Game.State.PAUSED&&g.player.screenX()==x,"pause freezes simulation");
        g.action(); check(g.state==Game.State.PLAYING,"resume");
        g=playing(); g.player.reset(10,16); g.direction(Game.UP); g.ghosts[0].reset(10,16); g.ghosts[0].wait=0; tick(g,1);
        check(g.state==Game.State.DYING&&g.lives==2,"normal collision costs life");
        tick(g,200); check(g.state==Game.State.PLAYING&&g.lives==2,"respawn");
        g=playing(); g.power=5; g.ghosts[0].reset(10,16); g.ghosts[0].wait=0; tick(g,1);
        check(g.score>=200&&g.ghosts[0].wait>0&&g.lives==3,"powered collision eats ghost");
        g=playing(); g.lives=1; g.ghosts[0].reset(10,16); g.ghosts[0].wait=0; tick(g,1); tick(g,100);
        check(g.state==Game.State.OVER,"last life ends run");
        int high=g.high; g.action(); check(g.lives==3&&g.score==0&&g.high==high,"restart preserves high score");
        g=playing(); for(int[] row:g.pellets) java.util.Arrays.fill(row,0);
        g.pellets[16][10]=1; g.remaining=1; tick(g,1);
        check(g.state==Game.State.CLEAR,"last dot clears stage");
        tick(g,130); check(g.level==2&&g.remaining==dots&&g.state==Game.State.READY,"next stage resets maze");
        g=playing(); g.score=9990; g.player.reset(2,1); g.direction(Game.DOWN); tick(g,1);
        check(g.lives==4&&g.score==10000,"extra life at ten thousand");
        g=new Game(); g.start();
        for(int i=0;i<100000;i++) {
            if(i%23==0) g.direction((i/23)%4);
            if(g.state==Game.State.OVER) g.start();
            g.update(1f/60);
            check(!g.wall(g.player.x,g.player.y),"player stays on floor");
            for(Game.Actor ghost:g.ghosts) check(!g.wall(ghost.x,ghost.y),"ghost stays on floor");
        }
        System.out.println("PASS: "+checks+" checks (including 100,000 simulation frames)");
    }
}
