package com.ab25cq.games;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.window.OnBackInvokedDispatcher;

/** Shared exit control. Finishing invokes each game's normal pause/save/release lifecycle. */
public abstract class GameActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::finish);
    }
    @Override public void setContentView(View game) {
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(0xff080d1c);
        LinearLayout bar=new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL);
        Button home=new Button(this);
        home.setText("‹ Games"); home.setTextSize(13); home.setTextColor(0xff50dfad);
        home.setBackgroundColor(0xff15263b); home.setOnClickListener(v->finish());
        home.setFocusable(false); // The game retains D-pad ownership; SELECT provides controller navigation.
        int height=Math.round(42*getResources().getDisplayMetrics().density);
        bar.addView(home,new LinearLayout.LayoutParams(-2,height));
        TextView help=new TextView(this); help.setText("  SELECT / Back: game menu");
        help.setTextSize(11); help.setTextColor(0xff8399b6);
        bar.addView(help,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(bar,new LinearLayout.LayoutParams(-1,height));
        root.addView(game,new LinearLayout.LayoutParams(-1,0,1));
        root.setOnApplyWindowInsetsListener((v,insets)-> {
            Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
            return WindowInsets.CONSUMED;
        });
        super.setContentView(root); game.requestFocus(); root.requestApplyInsets();
    }
    protected final boolean handleMenuKey(KeyEvent event) {
        if(event.getKeyCode()!=KeyEvent.KEYCODE_BUTTON_SELECT&&event.getKeyCode()!=KeyEvent.KEYCODE_F1) return false;
        if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)finish();
        return true;
    }
}
