package com.zcshou.gogogo;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;

public final class BeginnerGuideActivity extends BaseActivity {
    static final String SHOWN_KEY = "beginner_guide_shown";
    private static final String PAGE_KEY = "beginner_guide_page";
    private static final int AUTHORIZATION_PAGE = 1;
    private static final int[] TITLES = {
            R.string.beginner_guide_map, R.string.beginner_guide_permissions, R.string.beginner_guide_route
    };
    private static final int[] DETAILS = {
            R.string.beginner_guide_map_detail, R.string.beginner_guide_permissions_detail,
            R.string.beginner_guide_route_detail
    };

    private int page;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_beginner_guide);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        if (state != null) {
            page = state.getInt(PAGE_KEY);
        }
        findViewById(R.id.beginner_guide_skip).setOnClickListener(view -> finish());
        findViewById(R.id.beginner_guide_permissions).setOnClickListener(view ->
                startActivity(new Intent(this, PermissionSetupActivity.class)));
        findViewById(R.id.beginner_guide_back).setOnClickListener(view -> {
            page--;
            renderPage();
        });
        findViewById(R.id.beginner_guide_next).setOnClickListener(view -> {
            if (isLastPage()) {
                finish();
            } else {
                page++;
                renderPage();
            }
        });
        renderPage();
    }

    private boolean isLastPage() {
        return page == TITLES.length - 1;
    }

    private void renderPage() {
        TextView progress = findViewById(R.id.beginner_guide_progress);
        TextView heading = findViewById(R.id.beginner_guide_heading);
        TextView detail = findViewById(R.id.beginner_guide_detail);
        Button next = findViewById(R.id.beginner_guide_next);
        progress.setText(getString(R.string.beginner_guide_progress, page + 1, TITLES.length));
        heading.setText(TITLES[page]);
        detail.setText(DETAILS[page]);
        next.setText(isLastPage() ? R.string.beginner_guide_done : R.string.beginner_guide_next);
        findViewById(R.id.beginner_guide_back).setVisibility(page == 0 ? View.GONE : View.VISIBLE);
        findViewById(R.id.beginner_guide_permissions)
                .setVisibility(page == AUTHORIZATION_PAGE ? View.VISIBLE : View.GONE);
        ScrollView scroll = findViewById(R.id.beginner_guide_content);
        scroll.scrollTo(0, 0);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt(PAGE_KEY, page);
        super.onSaveInstanceState(state);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
