package com.ab25cq.games.pipe;

public final class CharacterTouchTest {
    static void check(boolean condition,String message) { if(!condition)throw new AssertionError(message); }
    public static void main(String[] args) {
        CharacterTouch touch=new CharacterTouch();
        touch.press(31,170,350,300,350);
        check(touch.movement()==-1&&!touch.jump(),"touch left walks left");
        touch.press(82,430,350,300,350);
        check(touch.movement()==1&&!touch.jump(),"new right contact walks right");
        touch.release(82); check(touch.movement()==-1,"releasing one finger preserves other finger");
        touch.clear(); touch.press(7,170,200,300,350);
        check(touch.movement()==-1&&touch.jump(),"upper left jumps left");
        touch.clear(); touch.press(7,430,200,300,350);
        check(touch.movement()==1&&touch.jump(),"upper right jumps right");
        touch.clear(); touch.press(7,308,200,300,350);
        check(touch.movement()==0&&touch.jump(),"directly above jumps vertically with finger tolerance");
        touch.clear(); touch.press(7,430,350,300,350);
        touch.drag(7,430,350,500,350,8);
        check(touch.movement()==1&&!touch.jump(),"stationary finger does not reverse as player passes");
        touch.drag(7,430,200,500,350,8);
        check(touch.movement()==-1&&touch.jump(),"drag reselects relative to new player location");
        touch.clear(); check(!touch.active()&&!touch.jump()&&touch.movement()==0,"cancel clears all inputs");
        // Exercise the actual simulation with each touch gesture, not just zone classification.
        for(int direction=-1;direction<=1;direction++) {
            Game game=new Game(); game.start(); game.spawned=game.total; game.pow=0;
            game.x=300; game.y=430; game.vx=0;
            touch.clear(); touch.press(3,311+direction*100,350,311,445);
            game.move(touch.movement()); game.jump(touch.jump());
            for(int i=0;i<12;i++)game.update(1f/120);
            check(game.y<430,"above touch actually initiates jump");
            check(direction==0?game.x==300:direction<0?game.x<300:game.x>300,"jump follows requested direction");
            touch.release(3); game.move(touch.movement()); game.jump(touch.jump());
            for(int i=0;i<120;i++)game.update(1f/120);
            check(game.vx==0,"releasing touch stops horizontal input");
        }
        System.out.println("PASS: character-relative gestures, multi-touch, drag, cancel and jump simulation");
    }
}
