package com.parcel.pickup;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ParcelAdapter extends BaseAdapter {

    public interface Listener {
        void onTake(Parcel parcel);

        void onDelete(Parcel parcel);
    }

    private final Context context;
    private final Listener listener;
    private final LayoutInflater inflater;
    private final List<Parcel> data = new ArrayList<>();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public ParcelAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        this.inflater = LayoutInflater.from(context);
    }

    public void setData(List<Parcel> parcels) {
        data.clear();
        if (parcels != null) data.addAll(parcels);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return data.size();
    }

    @Override
    public Parcel getItem(int position) {
        return data.get(position);
    }

    @Override
    public long getItemId(int position) {
        return data.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_parcel, parent, false);
            holder = new ViewHolder();
            holder.card = convertView.findViewById(R.id.card);
            holder.avatar = convertView.findViewById(R.id.avatar);
            holder.station = convertView.findViewById(R.id.station);
            holder.sub = convertView.findViewById(R.id.sub);
            holder.pill = convertView.findViewById(R.id.pill);
            holder.code = convertView.findViewById(R.id.code);
            holder.copy = convertView.findViewById(R.id.copy);
            holder.foot = convertView.findViewById(R.id.foot);
            holder.action = convertView.findViewById(R.id.action);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        final Parcel parcel = getItem(position);
        String status = parcel.statusNow();

        holder.card.setBackgroundResource("pending".equals(status)
                ? R.drawable.bg_card_pending : R.drawable.bg_card);

        holder.avatar.setText(parcel.avatar());
        holder.avatar.setBackgroundResource("pending".equals(status)
                ? R.drawable.bg_avatar : R.drawable.bg_avatar_dim);

        holder.station.setText(parcel.station);
        holder.sub.setText(parcel.sub());

        if ("pending".equals(status)) {
            boolean urgent = parcel.isUrgent();
            holder.pill.setText(urgent ? "即将过期" : "待取");
            holder.pill.setBackgroundResource(urgent ? R.drawable.bg_pill_urgent : R.drawable.bg_pill_pending);
            holder.pill.setTextColor(urgent ? 0xFFD97706 : 0xFF059A4C);
        } else if ("taken".equals(status)) {
            holder.pill.setText("已取");
            holder.pill.setBackgroundResource(R.drawable.bg_pill_taken);
            holder.pill.setTextColor(0xFF6B7280);
        } else {
            holder.pill.setText("已过期");
            holder.pill.setBackgroundResource(R.drawable.bg_pill_expired);
            holder.pill.setTextColor(0xFF9AA0A6);
        }

        holder.code.setText(parcel.code);
        holder.code.setTextColor("pending".equals(status) ? 0xFF111820 : 0xFF9AA0A6);

        holder.copy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("取件码", parcel.code));
                Toast.makeText(context, "取件码已复制", Toast.LENGTH_SHORT).show();
            }
        });

        bindFoot(holder.foot, parcel, status);

        if ("pending".equals(status)) {
            holder.action.setText("✓ 标记已取");
            holder.action.setTextColor(0xFF05A04F);
            holder.action.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onTake(parcel);
                }
            });
        } else {
            holder.action.setText("删除");
            holder.action.setTextColor(0xFF9AA0A6);
            holder.action.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onDelete(parcel);
                }
            });
        }

        convertView.setAlpha("taken".equals(status) ? 0.72f : "expired".equals(status) ? 0.6f : 1f);
        return convertView;
    }

    private void bindFoot(TextView view, Parcel parcel, String status) {
        String text;
        int accentStart = -1;
        int accentColor = 0xFF8A9099;

        if ("pending".equals(status)) {
            String expiry = shortTime(parcel.expiresAt) + " 前取";
            text = format(parcel.arrivedAt) + " 到达 · " + expiry;
            accentStart = text.length() - expiry.length();
            accentColor = parcel.isUrgent() ? 0xFFE07800 : 0xFF8A9099;
        } else if ("taken".equals(status)) {
            text = "已取 · " + format(parcel.takenAt > 0 ? parcel.takenAt : parcel.expiresAt);
        } else {
            text = "已于 " + format(parcel.expiresAt) + " 过期";
        }

        SpannableString spannable = new SpannableString(text);
        spannable.setSpan(new ForegroundColorSpan(0xFF8A9099), 0, text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (accentStart >= 0) {
            spannable.setSpan(new ForegroundColorSpan(accentColor), accentStart, text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        view.setText(spannable);
    }

    private String format(long timestamp) {
        if (timestamp <= 0) return "";
        Calendar target = Calendar.getInstance();
        target.setTimeInMillis(timestamp);
        Calendar now = Calendar.getInstance();

        String time = timeFormat.format(new Date(timestamp));
        if (sameDay(target, now)) return "今天 " + time;

        now.add(Calendar.DAY_OF_MONTH, 1);
        if (sameDay(target, now)) return "明天 " + time;

        now.add(Calendar.DAY_OF_MONTH, -2);
        if (sameDay(target, now)) return "昨天 " + time;

        return (target.get(Calendar.MONTH) + 1) + "月" + target.get(Calendar.DAY_OF_MONTH) + "日 " + time;
    }

    private String shortTime(long timestamp) {
        Calendar target = Calendar.getInstance();
        target.setTimeInMillis(timestamp);
        if (sameDay(target, Calendar.getInstance())) {
            return timeFormat.format(new Date(timestamp));
        }
        return format(timestamp);
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private static class ViewHolder {
        View card;
        TextView avatar;
        TextView station;
        TextView sub;
        TextView pill;
        TextView code;
        TextView copy;
        TextView foot;
        TextView action;
    }
}
