package com.ab25cq.games.input;

public final class PlayerTapFireTest {
    static void check(boolean ok,String message) { if(!ok)throw new AssertionError(message); }
    public static void main(String[] args) {
        check(PlayerTouch.hits(101,202,100,200,20,20),"self hit");
        check(!PlayerTouch.hits(150,200,100,200,20,20),"surrounding touch remains movement");
        PlayerTouch touch=new PlayerTouch();touch.press(42,true);
        check(touch.firing()&&touch.movementPointer()==-1,"self tap never requests movement");
        touch.press(103,false);check(touch.firing()&&touch.movementPointer()==103,"move and fire on independent fingers");
        touch.release(42);check(!touch.firing()&&touch.movementPointer()==103,"release fire retains movement");
        touch.press(74,true);touch.release(103);check(touch.firing()&&touch.movementPointer()==-1,"release move retains fire");
        touch.press(333,true);touch.release(74);check(touch.firing(),"second firing finger remains pressed");
        touch.clear();check(!touch.firing()&&touch.movementPointer()==-1,"cancel clears pointer ownership");
        com.ab25cq.games.tank.Game tank=new com.ab25cq.games.tank.Game();tank.start();tank.spawned=tank.total;
        for(int[] row:tank.tiles)java.util.Arrays.fill(row,com.ab25cq.games.tank.Game.EMPTY);
        tank.player.x=100;tank.player.y=200;tank.player.dir=com.ab25cq.games.tank.Game.RIGHT;
        tank.requestShot();tank.shoot(false);tank.update(1f/120);
        check(tank.bullets.size()==1&&tank.bullets.get(0).friendly,"quick self tap survives release before next frame");
        check(tank.player.x==100&&tank.player.y==200&&tank.player.dir==com.ab25cq.games.tank.Game.RIGHT,"self tap preserves tank position and aim");
        for(int i=0;i<60;i++)tank.update(1f/120);
        check(tank.bullets.size()==1,"released tap fires only once");
        tank.requestShot();tank.pause();tank.action();tank.update(1f/120);
        check(tank.bullets.size()==1,"pause discards a queued tap");
        com.ab25cq.games.invaders.Game invaders=new com.ab25cq.games.invaders.Game();invaders.start();invaders.enemyTimer=100;
        invaders.requestShot();invaders.shoot(false);invaders.update(1f/120);
        check(invaders.bullets.size()==1&&invaders.bullets.get(0).friendly,"invader quick tap fires");
        check(invaders.playerX==com.ab25cq.games.invaders.Game.W/2f,"ship does not move for a self tap");
        for(int i=0;i<35;i++)invaders.update(1f/120);
        check(invaders.bullets.size()==1,"ship tap does not become continuous fire after release");
        invaders.requestShot();invaders.pause();invaders.action();invaders.update(1f/120);
        check(invaders.bullets.size()==1,"ship pause clears queued tap");
        System.out.println("PASS: self-tap firing, multi-touch ownership, quick taps, aim preservation and pause cancellation");
    }
}
