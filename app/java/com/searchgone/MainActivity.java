package com.searchgone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private Store store;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        if (store.agreed()) showMain();
        else showTerms();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!store.agreed()) return;
        if (ScreenReport.recording) showReport(ScreenReport.finish());
        refresh();
    }

    private void showReport(final String report) {
        ((TextView) findViewById(R.id.report)).setText(report);
        findViewById(R.id.copy).setVisibility(View.VISIBLE);
        findViewById(R.id.copy).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                        .setPrimaryClip(ClipData.newPlainText("SearchGone report", report));
                Toast.makeText(MainActivity.this, R.string.copied, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showTerms() {
        setContentView(R.layout.terms);
        final Button agree = (Button) findViewById(R.id.agree);
        ((CheckBox) findViewById(R.id.check)).setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton box, boolean checked) { agree.setEnabled(checked); }
        });
        agree.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                store.agree();
                showMain();
                refresh();
            }
        });
        findViewById(R.id.decline).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
    }

    private void showMain() {
        setContentView(R.layout.main);
        findViewById(R.id.open_settings).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        findViewById(R.id.app_info).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            }
        });
        findViewById(R.id.record).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (BlockerService.running) BlockerService.record();
                Toast.makeText(MainActivity.this,
                        BlockerService.running ? R.string.recording : R.string.status_off, Toast.LENGTH_LONG).show();
            }
        });
        findViewById(R.id.set_limit).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askLimit(); }
        });
    }

    private void refresh() {
        ((TextView) findViewById(R.id.status)).setText(
                BlockerService.running ? R.string.status_on : R.string.status_off);
        findViewById(R.id.setup).setVisibility(BlockerService.running ? View.GONE : View.VISIBLE);
        int limit = store.limitMinutes();
        ((TextView) findViewById(R.id.usage)).setText(
                limit == 0 ? getString(R.string.no_limit)
                : store.locked() ? getString(R.string.locked)
                : getString(R.string.usage, store.usedMs() / 60_000, limit));
    }

    private void askLimit() {
        EditText input = (EditText) findViewById(R.id.minutes);
        final int minutes;
        try {
            minutes = Integer.parseInt(input.getText().toString());
        } catch (NumberFormatException e) {
            input.setError(getString(R.string.bad_minutes));
            return;
        }
        if (minutes > 1440) {
            input.setError(getString(R.string.bad_minutes));
        } else if (minutes == 0) {
            saveLimit(0);
        } else {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.confirm_title)
                    .setMessage(getString(R.string.confirm, minutes))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.set_limit, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) { saveLimit(minutes); }
                    })
                    .show();
        }
    }

    private void saveLimit(int minutes) {
        if (Limits.canChange(store.limitMinutes(), minutes, store.usedMs())) store.setLimitMinutes(minutes);
        else Toast.makeText(this, R.string.cannot_raise, Toast.LENGTH_LONG).show();
        refresh();
    }
}
