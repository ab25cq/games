package com.ab25cq.games.input;

import java.util.HashSet;

/** Keep movement and self-tap firing on independent fingers for both shooting games. */
public final class PlayerTouch {
    private int movement=-1;
    private final HashSet<Integer> firing=new HashSet<>();
    public static boolean hits(float x,float y,float playerX,float playerY,float halfWidth,float halfHeight) {
        return Math.abs(x-playerX)<=halfWidth&&Math.abs(y-playerY)<=halfHeight;
    }
    public void press(int pointer,boolean self) {
        if(self)firing.add(pointer);
        else if(movement<0)movement=pointer;
    }
    public void release(int pointer) { firing.remove(pointer);if(movement==pointer)movement=-1; }
    public void clear() { movement=-1;firing.clear(); }
    public int movementPointer() { return movement; }
    public boolean firing() { return !firing.isEmpty(); }
}
