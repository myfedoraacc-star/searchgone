package com.instagram.android;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

/** Stand-in with Instagram's package name and view ids, so the blocker can be tested on an emulator. */
public class FakeActivity extends Activity implements View.OnClickListener {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.main);
        findViewById(R.id.feed_tab).setOnClickListener(this);
        findViewById(R.id.search_tab).setOnClickListener(this);
        findViewById(R.id.deep_link).setOnClickListener(this);
    }

    @Override public void onClick(View v) {
        boolean feed = v.getId() == R.id.feed_tab;
        findViewById(R.id.feed_tab).setSelected(feed);
        findViewById(R.id.search_tab).setSelected(!feed);
        Log.i("FakeIG", feed ? "opened feed" : "opened explore");
    }
}
