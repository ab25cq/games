package com.ab25cq.games.invaders;

import java.util.Random;

public final class InvadersGameTest {
    static int checks;
    static void check(boolean condition,String message) { checks++;if(!condition)throw new AssertionError(message); }
    static void ticks(Game game,int frames) { for(int i=0;i<frames;i++)game.update(1f/120); }
    static Game fresh() { Game game=new Game();game.start();game.enemyTimer=100;return game; }
    static int coverCount(Game g) {
        int count=0;for(boolean[][] bunker:g.cover)for(boolean[] row:bunker)for(boolean cell:row)if(cell)count++;return count;
    }
    static void removeCover(Game g) { for(boolean[][] b:g.cover)for(boolean[] r:b)java.util.Arrays.fill(r,false); }
    static Game.Alien onlyAlien(Game game) {
        Game.Alien survivor=game.aliens.get(0);
        for(Game.Alien a:game.aliens)a.alive=a==survivor;
        game.remaining=1;return survivor;
    }
    public static void main(String[] args) {
        Game g=new Game();float fx=g.formationX;ticks(g,200);check(g.state==Game.State.TITLE&&g.formationX==fx,"title frozen");
        g.start();check(g.remaining==50&&g.lives==3&&g.aliens.size()==50,"new wave");
        g=fresh();g.move(-1);ticks(g,30);check(g.playerX<180,"left movement");
        g.move(1);ticks(g,600);check(g.playerX==Game.W-14,"right boundary");g.move(-1);ticks(g,600);check(g.playerX==14,"left boundary");
        g.move(0);float x=g.playerX;ticks(g,20);check(g.playerX==x,"release stops");
        g=fresh();ticks(g,400);check(g.march==-1&&g.formationY>=14,"fleet reverses and descends at edge");
        g=fresh();g.shoot(true);ticks(g,1);check(g.bullets.size()==1&&g.bullets.get(0).friendly,"player fire");
        ticks(g,15);check(g.bullets.size()==1,"shot cooldown");ticks(g,30);check(g.bullets.size()<=2,"player shot cap");
        g=fresh();Game.Alien a=g.aliens.get(0);g.bullets.add(new Game.Bullet(g.alienX(a),g.alienY(a)+10,true));ticks(g,1);
        check(!a.alive&&g.remaining==49&&g.score==30,"top alien hit scores");
        g=fresh();a=g.aliens.get(20);g.bullets.add(new Game.Bullet(g.alienX(a),g.alienY(a)+10,true));ticks(g,1);check(g.score==20,"middle alien score");
        g=fresh();a=g.aliens.get(49);g.bullets.add(new Game.Bullet(g.alienX(a),g.alienY(a)+10,true));ticks(g,1);check(g.score==10,"bottom alien score");
        g=fresh();g.enemyTimer=0;ticks(g,1);Game.Bullet shot=g.bullets.get(0);
        check(!shot.friendly&&shot.y>180,"only lowest invader in column fires");
        g=fresh();int before=coverCount(g);g.bullets.add(new Game.Bullet(Game.coverX(0)+10,Game.COVER_Y-3,false));ticks(g,4);
        check(coverCount(g)<before&&g.bullets.isEmpty(),"enemy shot damages bunker");
        g=fresh();before=coverCount(g);g.bullets.add(new Game.Bullet(Game.coverX(0)+3,Game.COVER_Y+42,true));ticks(g,4);
        check(coverCount(g)<before&&g.bullets.isEmpty(),"own shot chips bunker from below");
        g=fresh();g.bullets.add(new Game.Bullet(Game.coverX(0)+28,Game.COVER_Y+43,true));ticks(g,2);
        check(g.bullets.size()==1,"bunker arch permits shots through empty cells");
        g=fresh();removeCover(g);g.shield=0;g.bullets.add(new Game.Bullet(g.playerX,Game.SHIP_Y-11,false));ticks(g,2);
        check(g.lives==2&&!g.playerAlive,"enemy bullet costs life");ticks(g,145);check(g.playerAlive&&g.shield>0,"respawn shield");
        g=fresh();g.bullets.add(new Game.Bullet(g.playerX,Game.SHIP_Y-11,false));ticks(g,2);check(g.lives==3,"shield absorbs hit");
        g=fresh();g.shield=0;g.lives=1;g.bullets.add(new Game.Bullet(g.playerX,Game.SHIP_Y-11,false));ticks(g,2);
        check(g.state==Game.State.OVER&&g.lives==0,"last ship ends game");g.action();check(g.state==Game.State.PLAYING&&g.lives==3,"restart");
        g=fresh();g.formationY=240;ticks(g,1);check(g.state==Game.State.OVER&&g.overReason.equals("INVADERS LANDED"),"landing ends run even with lives");
        g=fresh();g.ufoTimer=0;ticks(g,1);check(g.ufoActive,"mystery ship appears");
        g.ufoX=200;g.bullets.add(new Game.Bullet(200,46,true));ticks(g,1);check(!g.ufoActive&&g.score>=50&&g.score<=300,"mystery ship bonus");
        g=fresh();g.bullets.add(new Game.Bullet(210,250,true));g.bullets.add(new Game.Bullet(210,240,false));ticks(g,1);check(g.bullets.isEmpty(),"opposing bullets cancel");
        g=fresh();a=onlyAlien(g);g.bullets.add(new Game.Bullet(g.alienX(a),g.alienY(a)+10,true));ticks(g,1);
        check(g.state==Game.State.CLEAR&&g.score==530,"wave clear bonus");ticks(g,310);
        check(g.level==2&&g.remaining==50&&g.state==Game.State.PLAYING&&coverCount(g)>0,"new wave restores bunkers");
        g=fresh();g.score=4980;a=g.aliens.get(0);g.bullets.add(new Game.Bullet(g.alienX(a),g.alienY(a)+10,true));ticks(g,1);
        check(g.lives==4&&g.high==5010,"extra life and high score");
        g=fresh();g.move(1);g.shoot(true);g.pause();x=g.playerX;fx=g.formationX;ticks(g,100);
        check(g.playerX==x&&g.formationX==fx&&g.bullets.isEmpty(),"pause freezes simulation");g.action();ticks(g,1);check(g.playerX==x&&g.bullets.isEmpty(),"resume clears inputs");
        Random random=new Random(155);g=new Game();g.start();
        for(int i=0;i<100000;i++) {
            if(i%25==0) { g.move(random.nextInt(3)-1);g.shoot(random.nextBoolean()); }
            if(g.state==Game.State.OVER)g.action();g.update(1f/120);
            check(Float.isFinite(g.playerX)&&g.playerX>=14&&g.playerX<=Game.W-14,"ship bounded");
            int living=0;for(Game.Alien alien:g.aliens)if(alien.alive) {
                living++;float xx=g.alienX(alien);check(Float.isFinite(xx)&&xx>=24&&xx<=Game.W-24,"formation inside arena");
            }
            check(living==g.remaining&&g.remaining>=0&&g.remaining<=50&&g.lives>=0,"alien and life counters valid");
            check(g.bullets.size()<=8,"projectile limit");
        }
        System.out.println("PASS: invader defense "+checks+" checks (including 100,000 frames)");
    }
}
