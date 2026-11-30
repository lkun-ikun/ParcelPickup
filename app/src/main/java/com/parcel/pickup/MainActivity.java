package com.parcel.pickup;

import android.Manifest;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends android.app.Activity implements ParcelAdapter.Listener {

    private static final int REQ_SMS = 100;
    private static final int REQ_NOTIFICATION = 101;

    private ParcelDb db;
    private ParcelAdapter adapter;
    private List<Parcel> all = new ArrayList<>();
    private String filter = "all";

    private TextView pendingCount;
    private TextView todayCount;
    private TextView urgentCount;
    private TextView tip;
    private TextView copyAll;
    private TextView chipAll;
    private TextView chipPending;
    private TextView chipTaken;
    private TextView chipExpired;
    private TextView emptyTitle;
    private TextView emptySub;
    private View empty;
    private View permBanner;
    private ListView listView;
    private boolean scanning = false;
    private boolean coldStart = true;

    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private final BroadcastReceiver refreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = ParcelDb.get(this);
        bindViews();
        setupList();
        setupChips();
        setupMenu();
        findViewById(R.id.fab).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AddActivity.class));
            }
        });
        permBanner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestSmsPermissions();
            }
        });

        NotificationHelper.ensureChannel(this);
        requestSmsPermissions();
        refresh();
    }

    private void bindViews() {
        pendingCount = findViewById(R.id.pendingCount);
        todayCount = findViewById(R.id.todayCount);
        urgentCount = findViewById(R.id.urgentCount);
        tip = findViewById(R.id.tip);
        copyAll = findViewById(R.id.copyAll);
        chipAll = findViewById(R.id.chipAll);
        chipPending = findViewById(R.id.chipPending);
        chipTaken = findViewById(R.id.chipTaken);
        chipExpired = findViewById(R.id.chipExpired);
        empty = findViewById(R.id.empty);
        emptyTitle = findViewById(R.id.emptyTitle);
        emptySub = findViewById(R.id.emptySub);
        permBanner = findViewById(R.id.permBanner);
        listView = findViewById(R.id.list);
    }

    private void setupList() {
        adapter = new ParcelAdapter(this, this);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                copyCode(adapter.getItem(position).code);
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showItemActions(adapter.getItem(position));
                return true;
            }
        });
    }

    private void setupChips() {
        chipAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                filter = "all";
                refresh();
            }
        });
        chipPending.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                filter = "pending";
                refresh();
            }
        });
        chipTaken.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                filter = "taken";
                refresh();
            }
        });
        chipExpired.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                filter = "expired";
                refresh();
            }
        });
    }

    private void setupMenu() {
        findViewById(R.id.menu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PopupMenu popup = new PopupMenu(MainActivity.this, v);
                popup.getMenu().add(0, 1, 0, "重新扫描短信");
                popup.getMenu().add(0, 2, 1, "模拟一条取件短信");
                popup.getMenu().add(0, 3, 2, "清空所有数据");
                popup.getMenu().add(0, 4, 3, "关于");
                popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
                    @Override
                    public boolean onMenuItemClick(android.view.MenuItem item) {
                        switch (item.getItemId()) {
                            case 1:
                                scanInbox(true, true);
                                return true;
                            case 2:
                                simulateSms();
                                return true;
                            case 3:
                                confirmClear();
                                return true;
                            case 4:
                                showAbout();
                                return true;
                        }
                        return false;
                    }
                });
                popup.show();
            }
        });
    }

    private void refresh() {
        all = db.all();

        int pending = 0;
        int taken = 0;
        int expired = 0;
        int today = 0;
        int urgent = 0;
        long earliest = Long.MAX_VALUE;

        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        long todayStart = start.getTimeInMillis();

        for (Parcel p : all) {
            String status = p.statusNow();
            if ("pending".equals(status)) {
                pending++;
                if (p.expiresAt < earliest) earliest = p.expiresAt;
                if (p.expiresAt - System.currentTimeMillis() < 4L * 3600 * 1000) urgent++;
            } else if ("taken".equals(status)) {
                taken++;
            } else {
                expired++;
            }
            if (p.arrivedAt >= todayStart) today++;
        }

        pendingCount.setText(String.valueOf(pending));
        todayCount.setText(String.valueOf(today));
        urgentCount.setText(String.valueOf(urgent));
        chipAll.setText("全部 " + all.size());
        chipPending.setText("待取 " + pending);
        chipTaken.setText("已取 " + taken);
        chipExpired.setText("已过期 " + expired);

        if (pending == 0) {
            tip.setText("暂无待取件，添加一条试试");
            copyAll.setVisibility(View.GONE);
        } else {
            tip.setText("最近一件 " + shortTime(earliest) + " 前取");
            copyAll.setVisibility(View.VISIBLE);
        }
        copyAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyPending();
            }
        });

        List<Parcel> filtered = new ArrayList<>();
        for (Parcel p : all) {
            if ("all".equals(filter) || filter.equals(p.statusNow())) {
                filtered.add(p);
            }
        }
        adapter.setData(filtered);

        if (filtered.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            listView.setVisibility(View.GONE);
            if ("pending".equals(filter)) {
                emptyTitle.setText("没有待取件");
                emptySub.setText("所有包裹都取完啦");
            } else if ("taken".equals(filter)) {
                emptyTitle.setText("还没有已取记录");
                emptySub.setText("取件后点「标记已取」会出现在这里");
            } else if ("expired".equals(filter)) {
                emptyTitle.setText("没有过期记录");
                emptySub.setText("过期的取件码会自动归到这里");
            } else {
                emptyTitle.setText("还没有取件码");
                emptySub.setText("收到取件短信会自动出现在这里");
            }
        } else {
            empty.setVisibility(View.GONE);
            listView.setVisibility(View.VISIBLE);
        }

        updateChips();
        updatePermissionBanner();
    }

    private void updateChips() {
        TextView[] chips = new TextView[]{chipAll, chipPending, chipTaken, chipExpired};
        String[] keys = new String[]{"all", "pending", "taken", "expired"};
        for (int i = 0; i < chips.length; i++) {
            boolean active = keys[i].equals(filter);
            chips[i].setBackgroundResource(active ? R.drawable.bg_chip_active : R.drawable.bg_chip);
            chips[i].setTextColor(active ? 0xFFFFFFFF : 0xFF5C646D);
        }
    }

    private void updatePermissionBanner() {
        permBanner.setVisibility(hasSmsPermission() ? View.GONE : View.VISIBLE);
    }

    private boolean hasSmsPermission() {
        return checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestSmsPermissions() {
        if (Build.VERSION.SDK_INT >= 23 && !hasSmsPermission()) {
            requestPermissions(new String[]{
                    Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.READ_SMS
            }, REQ_SMS);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIFICATION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_SMS) {
            if (hasSmsPermission()) {
                scanInbox(false, true);
                refresh();
            } else {
                Toast.makeText(this, "没有短信权限，只能手动添加取件码", Toast.LENGTH_LONG).show();
                refresh();
            }
        }
    }

    /** 每次回到前台做一次轻量自检；1 分钟内不重复扫。 */
    private void autoScanIfDue() {
        if (!hasSmsPermission()) return;
        SharedPreferences sp = getSharedPreferences("pickup", MODE_PRIVATE);
        long last = sp.getLong("last_scan", 0);
        if (System.currentTimeMillis() - last > 60 * 1000) {
            scanInbox(false, false);
        }
    }

    /**
     * @param manual true 表示用户主动点“重新扫描短信”，会提示进度
     * @param full   true 表示从头扫全部收件箱，false 表示只扫上次之后的新短信
     */
    private void scanInbox(final boolean manual, final boolean full) {
        if (!hasSmsPermission()) {
            if (manual) {
                Toast.makeText(this, "请先授予短信权限", Toast.LENGTH_SHORT).show();
                requestSmsPermissions();
            }
            return;
        }
        if (scanning) return;
        scanning = true;

        if (manual) {
            Toast.makeText(this, "正在扫描短信…", Toast.LENGTH_SHORT).show();
        }

        final SharedPreferences sp = getSharedPreferences("pickup", MODE_PRIVATE);
        // 往前多扫一天，防止短信延迟到达或上次扫描边界漏掉；重复的由数据库去重
        final long since = full ? 0 : Math.max(0, sp.getLong("last_scan", 0) - 24L * 3600 * 1000);

        new Thread(new Runnable() {
            @Override
            public void run() {
                final int added = SmsProcessor.importInbox(MainActivity.this, since);
                sp.edit().putLong("last_scan", System.currentTimeMillis()).apply();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        scanning = false;
                        refresh();
                        if (manual || added > 0) {
                            Toast.makeText(MainActivity.this,
                                    added > 0 ? "已补入 " + added + " 条取件短信" : "没有发现新的取件短信",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }).start();
    }

    private void simulateSms() {
        SmsProcessor.handle(this,
                "【菜鸟驿站】您的包裹已到阳光花园店，取件码 8-2-3041，货架3层，请于今日21:00前取件。",
                "10690000", System.currentTimeMillis(), true);
        refresh();
        Toast.makeText(this, "已模拟一条取件短信", Toast.LENGTH_SHORT).show();
    }

    private void showItemActions(final Parcel parcel) {
        final List<String> items = new ArrayList<>();
        items.add("复制取件码");
        if ("pending".equals(parcel.statusNow())) items.add("标记已取");
        items.add("删除");

        new AlertDialog.Builder(this)
                .setTitle(parcel.station)
                .setItems(items.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        String action = items.get(which);
                        if ("复制取件码".equals(action)) {
                            copyCode(parcel.code);
                        } else if ("标记已取".equals(action)) {
                            onTake(parcel);
                        } else {
                            onDelete(parcel);
                        }
                    }
                })
                .show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("清空所有数据")
                .setMessage("确定要删除全部取件码吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        db.clear();
                        refresh();
                        Toast.makeText(MainActivity.this, "已清空", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("关于取件码")
                .setMessage("本地单机版 v1.0\n\n收到取件短信后自动解析并存到手机本地，不联网、不上传。\n\n长按卡片可以复制、标记已取或删除。")
                .setPositiveButton("知道了", null)
                .show();
    }

    private void copyCode(String code) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("取件码", code));
        Toast.makeText(this, "取件码已复制", Toast.LENGTH_SHORT).show();
    }

    private void copyPending() {
        StringBuilder sb = new StringBuilder();
        for (Parcel p : all) {
            if (!"pending".equals(p.statusNow())) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(p.code).append("  ").append(p.station);
        }
        if (sb.length() == 0) {
            Toast.makeText(this, "暂无待取件", Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("待取码", sb.toString()));
        Toast.makeText(this, "已复制全部待取码", Toast.LENGTH_SHORT).show();
    }

    private String shortTime(long timestamp) {
        Calendar target = Calendar.getInstance();
        target.setTimeInMillis(timestamp);
        if (sameDay(target, Calendar.getInstance())) {
            return timeFormat.format(new Date(timestamp));
        }
        return (target.get(Calendar.MONTH) + 1) + "月" + target.get(Calendar.DAY_OF_MONTH)
                + "日 " + timeFormat.format(new Date(timestamp));
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    @Override
    public void onTake(Parcel parcel) {
        db.updateStatus(parcel.id, "taken", System.currentTimeMillis());
        refresh();
        Toast.makeText(this, "已标记为已取", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDelete(final Parcel parcel) {
        new AlertDialog.Builder(this)
                .setTitle("删除这条取件码？")
                .setMessage(parcel.station + "\n" + parcel.code)
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        db.delete(parcel.id);
                        refresh();
                        Toast.makeText(MainActivity.this, "已删除", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerReceiver(refreshReceiver, new IntentFilter(SmsProcessor.ACTION_REFRESH));
        refresh();
        if (coldStart) {
            // 每次冷启动都补扫一次，防止被强制停止/漏收
            coldStart = false;
            scanInbox(false, false);
        } else {
            autoScanIfDue();
        }
    }

    @Override
    protected void onPause() {
        unregisterReceiver(refreshReceiver);
        super.onPause();
    }
}
