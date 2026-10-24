package com.ab25cq.games.tank;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

public final class TankGameTest {
    static int checks;
    static void check(boolean condition,String message) { checks++;if(!condition)throw new AssertionError(message); }
    static void ticks(Game g,int n) { for(int i=0;i<n;i++)g.update(1f/120); }
    static Game fresh() {
        Game g=new Game();g.start();g.spawned=g.total;
        for(int[] row:g.tiles)Arrays.fill(row,Game.EMPTY);
        return g;
    }
    static Game.Tank enemy(Game g,float x,float y,int kind) {
        Game.Tank e=new Game.Tank(x,y,kind);e.turn=e.cooldown=100;g.enemies.add(e);return e;
    }
    static void hit(Game g,Game.Tank e) { g.bullets.add(new Game.Bullet(e.x,e.y-13,Game.DOWN,true,false));ticks(g,1); }
    public static void main(String[] args) {
        Game g=new Game();ticks(g,200);check(g.state==Game.State.TITLE&&g.spawned==0,"title frozen");
        g.start();ticks(g,130);check(g.spawned==1&&g.enemies.size()==1,"enemy spawn");
        check(g.enemies.get(0).spawn>0,"spawn telegraph");
        // All spawn lanes and the approach to HQ connect once destructible bricks are removed.
        boolean[][] seen=new boolean[13][13];ArrayDeque<Integer> queue=new ArrayDeque<>();queue.add(12*13+4);seen[12][4]=true;
        while(!queue.isEmpty()) {
            int cell=queue.remove(),x=cell%13,y=cell/13;
            for(int d=0;d<4;d++) {
                int xx=x+Game.DX[d],yy=y+Game.DY[d];
                if(xx<0||yy<0||xx>=13||yy>=13||seen[yy][xx]||(xx==6&&yy==12))continue;
                int tile=g.tiles[yy*2][xx*2];if(tile==Game.STEEL||tile==Game.WATER)continue;
                seen[yy][xx]=true;queue.add(yy*13+xx);
            }
        }
        check(seen[0][0]&&seen[0][6]&&seen[0][12]&&seen[11][6],"all enemy lanes reach HQ approach");
        g=fresh();g.player.x=80;g.player.y=300;g.move(Game.UP);ticks(g,60);
        check(g.player.y<260&&g.player.dir==Game.UP,"up movement");
        g.move(Game.NONE);float y=g.player.y;ticks(g,20);check(g.player.y==y,"release stops");
        g.player.x=12;g.move(Game.LEFT);ticks(g,100);check(g.player.x>=12,"arena boundary");
        g=fresh();g.player.x=88;g.player.y=124;g.tiles[5][5]=Game.BRICK;g.move(Game.UP);ticks(g,100);
        check(g.player.y>=108,"bricks block tank");
        g=fresh();g.player.x=88;g.player.y=124;g.tiles[5][5]=Game.WATER;g.move(Game.UP);ticks(g,100);
        check(g.player.y>=108,"water blocks tank");
        g=fresh();g.player.x=88;g.player.y=124;g.tiles[5][5]=Game.FOREST;g.move(Game.UP);ticks(g,80);
        check(g.player.y<100,"forest permits tank");
        g=fresh();g.tiles[5][5]=Game.BRICK;g.bullets.add(new Game.Bullet(88,106,Game.UP,true,false));ticks(g,10);
        check(g.tiles[5][5]==Game.EMPTY&&g.bullets.isEmpty(),"bullet destroys brick");
        g=fresh();g.tiles[5][5]=Game.STEEL;g.bullets.add(new Game.Bullet(88,106,Game.UP,true,false));ticks(g,10);
        check(g.tiles[5][5]==Game.STEEL&&g.bullets.isEmpty(),"steel stops basic shot");
        g.bullets.add(new Game.Bullet(88,106,Game.UP,true,true));ticks(g,10);check(g.tiles[5][5]==Game.EMPTY,"upgraded shot breaks steel");
        g=fresh();g.tiles[5][5]=Game.WATER;g.bullets.add(new Game.Bullet(88,106,Game.UP,true,false));ticks(g,15);
        check(g.bullets.size()==1&&g.bullets.get(0).y<80,"shots cross water");
        g=fresh();g.player.x=80;g.player.y=300;g.shoot(true);ticks(g,1);check(g.bullets.size()==1,"fire");
        ticks(g,20);check(g.bullets.size()==1,"fire cooldown");ticks(g,40);check(g.bullets.size()<=2,"player shot limit");
        g=fresh();Game.Tank e=enemy(g,120,120,2);hit(g,e);check(e.hp==1&&g.enemies.size()==1,"armor requires two hits");
        hit(g,e);check(g.enemies.isEmpty()&&g.killed==1&&g.score==300,"armored kill scores");
        g=fresh();g.player.x=80;g.player.y=300;g.shield=0;g.bullets.add(new Game.Bullet(80,285,Game.DOWN,false,false));ticks(g,2);
        check(!g.playerAlive&&g.lives==2,"player loses life");ticks(g,230);check(g.playerAlive&&g.shield>0,"protected respawn");
        g=fresh();g.bullets.add(new Game.Bullet(g.player.x,g.player.y-13,Game.DOWN,false,false));ticks(g,1);
        check(g.lives==3&&g.playerAlive,"shield absorbs shot");
        g=fresh();g.shield=0;g.lives=1;g.bullets.add(new Game.Bullet(g.player.x,g.player.y-13,Game.DOWN,false,false));ticks(g,1);
        check(g.state==Game.State.OVER&&g.lives==0,"last tank game over");g.action();check(g.lives==3&&g.state==Game.State.PLAYING,"restart");
        g=fresh();g.bullets.add(new Game.Bullet(208,383,Game.DOWN,false,false));ticks(g,2);
        check(!g.baseAlive&&g.state==Game.State.OVER,"base loss ends run");
        g=fresh();g.bullets.add(new Game.Bullet(208,383,Game.DOWN,true,false));ticks(g,2);
        check(!g.baseAlive&&g.state==Game.State.OVER,"own shot can damage base");
        g=fresh();g.bullets.add(new Game.Bullet(100,100,Game.RIGHT,true,false));g.bullets.add(new Game.Bullet(108,100,Game.LEFT,false,false));ticks(g,1);
        check(g.bullets.isEmpty(),"opposing bullets cancel");
        g=fresh();g.items.add(new Game.Item(g.player.x,g.player.y,0));ticks(g,1);check(g.shield==10,"shield pickup");
        g.items.add(new Game.Item(g.player.x,g.player.y,1));ticks(g,1);check(g.rapid==12,"rapid pickup");
        enemy(g,100,100,0);enemy(g,300,100,1);g.items.add(new Game.Item(g.player.x,g.player.y,2));ticks(g,1);
        check(g.enemies.isEmpty()&&g.killed==2,"bomb pickup clears enemies");
        g=fresh();g.killed=3;e=enemy(g,100,100,0);hit(g,e);check(g.items.size()==1,"fourth enemy drops item");
        g=fresh();g.killed=g.total-1;e=enemy(g,100,100,0);hit(g,e);check(g.state==Game.State.CLEAR&&g.score==600,"wave clear bonus");
        ticks(g,310);check(g.level==2&&g.total==14&&g.baseAlive&&g.state==Game.State.PLAYING,"next stage reloads defenses");
        g=fresh();g.score=4950;e=enemy(g,100,100,0);hit(g,e);check(g.lives==4&&g.high==5050,"extra life and high score");
        g=fresh();g.move(Game.UP);g.shoot(true);g.pause();y=g.player.y;ticks(g,100);
        check(g.player.y==y&&g.bullets.isEmpty(),"pause freezes input");g.action();ticks(g,1);check(g.player.y==y&&g.bullets.isEmpty(),"resume clears held controls");
        Random random=new Random(97);g=new Game();g.start();
        for(int i=0;i<100000;i++) {
            if(i%25==0) { g.move(random.nextInt(5)-1);g.shoot(random.nextBoolean()); }
            if(g.state==Game.State.OVER)g.action();g.update(1f/120);
            check(Float.isFinite(g.player.x)&&Float.isFinite(g.player.y)&&g.player.x>=12&&g.player.y>=12&&g.player.x<=404&&g.player.y<=404,"player bounded");
            check(g.killed<=g.spawned&&g.spawned<=g.total&&g.lives>=0,"wave counters valid");
            check(g.enemies.size()<=4&&g.bullets.size()<50,"entities bounded");
            for(Game.Tank tank:g.enemies)check(Float.isFinite(tank.x)&&Float.isFinite(tank.y)&&tank.hp>0&&tank.x>=12&&tank.x<=404&&tank.y>=12&&tank.y<=404,"enemy bounded");
        }
        System.out.println("PASS: tank defense "+checks+" checks (including 100,000 frames)");
    }
}
