package com.ab25cq.games.pipe;

import java.util.Random;

public final class PipeGameTest {
    static int checks;
    static void check(boolean ok,String message) { checks++; if(!ok)throw new AssertionError(message); }
    static void tick(Game g,int frames) { for(int i=0;i<frames;i++)g.update(1f/120); }
    static Game fresh() { Game g=new Game(); g.start(); g.spawned=g.total; return g; }
    static Game.Enemy enemy(Game g,float x,float y) {
        Game.Enemy e=new Game.Enemy(x,y,0,0); e.grounded=true; g.enemies.add(e); return e;
    }
    public static void main(String[] args) {
        Game g=new Game(); tick(g,120); check(g.state==Game.State.TITLE&&g.spawned==0,"title frozen");
        g.start(); check(g.state==Game.State.PLAYING&&g.lives==3,"start");
        tick(g,150); check(g.enemies.size()==1,"pipe spawns enemy");
        g=fresh(); float x=g.x; g.move(1); tick(g,60); check(g.x>x+60,"accelerates right");
        g.move(0); tick(g,60); check(g.vx==0,"release stops movement");
        g.x=639; g.vx=180; g.move(1); tick(g,10); check(g.x<30,"horizontal wrap");
        g=fresh(); g.x=70; g.jump(true); tick(g,10); check(g.y<430,"jump rises");
        tick(g,160); check(g.y==430&&g.grounded,"head bump returns to ground");
        float y=g.y; tick(g,100); check(g.y==y,"holding jump does not auto jump");
        g.jump(false); g.jump(true); tick(g,5); check(g.y<y,"second press jumps");
        g=fresh(); g.x=70; g.y=356; g.grounded=true; g.jump(true); tick(g,60);
        check(g.y<300,"jump reaches next platform height");
        g=fresh(); g.move(-1); g.jump(true); tick(g,100);
        check(g.y==356&&g.grounded,"floor to lower platform");
        g=fresh(); g.x=70; g.y=356; g.grounded=true; g.move(1); g.jump(true); tick(g,100);
        check(g.y==252&&g.grounded,"lower to middle platform");
        g=fresh(); g.x=320; g.y=252; g.grounded=true; g.move(1); g.jump(true); tick(g,100);
        check(g.y==148&&g.grounded,"middle to upper platform");
        g=fresh(); g.x=70; Game.Enemy e=enemy(g,70,364); g.jump(true); tick(g,35);
        check(e.flipped>0,"bump flips enemy above"); check(g.platforms[0].bump>0,"platform animates bump");
        g=fresh(); e=enemy(g,100,438); e.flipped=6; g.x=100; tick(g,1);
        check(g.enemies.isEmpty()&&g.killed==1&&g.score==800,"kick scores and removes flipped enemy");
        g=fresh(); e=enemy(g,100,438); e.flipped=.02f; tick(g,10);
        check(e.flipped<=0&&Math.abs(e.vx)>0,"flipped enemy recovers");
        g=fresh(); e=enemy(g,100,438); g.x=100; g.invincible=0; tick(g,1);
        check(g.state==Game.State.DYING&&g.lives==2,"enemy contact costs life");
        tick(g,200); check(g.state==Game.State.PLAYING&&g.invincible>0,"respawn protected");
        g=fresh(); g.lives=1; e=enemy(g,100,438); g.x=100; g.invincible=0; tick(g,220);
        check(g.state==Game.State.OVER&&g.lives==0,"game over"); g.action(); check(g.lives==3&&g.score==0,"restart");
        g=fresh(); g.x=310; g.y=430; g.grounded=true; e=enemy(g,100,438); g.jump(true); tick(g,2);
        check(g.pow==2&&e.flipped>0,"POW flips grounded enemy");
        g=fresh(); g.move(1); tick(g,20); g.pause(); x=g.x; tick(g,100); check(g.x==x,"pause freezes physics");
        g.action(); tick(g,30); check(Math.abs(g.vx)<.01f,"resume clears movement");
        g=fresh(); g.killed=g.total-1; e=enemy(g,100,438); e.flipped=6; g.x=100; tick(g,1);
        check(g.state==Game.State.CLEAR&&g.score==1800,"stage clear and bonus");
        tick(g,300); check(g.level==2&&g.pow==3&&g.state==Game.State.PLAYING,"next stage");
        g=fresh(); g.score=19900; e=enemy(g,100,438); e.flipped=6; g.x=100; tick(g,1);
        check(g.lives==4&&g.high==20700,"extra life and high score");
        // Long simulation exercises spawning, death, restarting, jumps and pause transitions.
        Random random=new Random(45); g=new Game(); g.start();
        for(int i=0;i<100000;i++) {
            if(i%37==0) { g.move(random.nextInt(3)-1); g.jump(random.nextBoolean()); }
            if(g.state==Game.State.OVER)g.action();
            g.update(1f/120);
            check(Float.isFinite(g.x)&&Float.isFinite(g.y)&&g.x>=-Game.PW&&g.x<=Game.W,"finite player");
            check(g.lives>=0&&g.pow>=0&&g.pow<=3&&g.killed<=g.total,"counters bounded");
            for(Game.Enemy en:g.enemies)check(Float.isFinite(en.x)&&Float.isFinite(en.y)&&en.y<=438.01f,"enemy bounded");
        }
        System.out.println("PASS: "+checks+" checks");
    }
}
