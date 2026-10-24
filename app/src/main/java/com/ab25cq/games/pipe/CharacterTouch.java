package com.ab25cq.games.pipe;

import java.util.HashMap;

/** Character-relative touch intent. A stationary finger keeps its chosen direction. */
public final class CharacterTouch {
    private static final class Contact {
        float x,y;
        int movement;
        boolean jump;
        long order;
    }
    private final HashMap<Integer,Contact> contacts=new HashMap<>();
    private long order;
    public boolean active() { return !contacts.isEmpty(); }
    public void press(int id,float x,float y,float playerCenterX,float playerCenterY) {
        Contact c=new Contact(); contacts.put(id,c); choose(c,x,y,playerCenterX,playerCenterY);
    }
    public void drag(int id,float x,float y,float playerCenterX,float playerCenterY,float slop) {
        Contact c=contacts.get(id);
        if(c!=null&&Math.hypot(x-c.x,y-c.y)>slop)choose(c,x,y,playerCenterX,playerCenterY);
    }
    private void choose(Contact c,float x,float y,float px,float py) {
        c.x=x; c.y=y; c.order=++order;
        c.movement=x<px-36?-1:x>px+36?1:0;
        c.jump=y<py-24;
    }
    public void release(int id) { contacts.remove(id); }
    public void clear() { contacts.clear(); }
    private Contact latest() {
        Contact last=null;
        for(Contact c:contacts.values())if(last==null||c.order>last.order)last=c;
        return last;
    }
    public int movement() { Contact c=latest(); return c==null?0:c.movement; }
    public boolean jump() {
        for(Contact c:contacts.values())if(c.jump)return true;
        return false;
    }
    public float x() { Contact c=latest(); return c==null?0:c.x; }
    public float y() { Contact c=latest(); return c==null?0:c.y; }
}
