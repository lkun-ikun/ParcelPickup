package com.parcel.pickup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

public class SmsReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }
        SmsMessage[] messages = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (messages == null || messages.length == 0) return;

        final PendingResult pendingResult = goAsync();
        final Context appContext = context.getApplicationContext();

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    StringBuilder body = new StringBuilder();
                    String sender = "";
                    long timestamp = 0;
                    for (SmsMessage message : messages) {
                        if (message == null) continue;
                        if (message.getOriginatingAddress() != null) {
                            sender = message.getOriginatingAddress();
                        }
                        if (message.getMessageBody() != null) {
                            body.append(message.getMessageBody());
                        }
                        if (message.getTimestampMillis() > 0) {
                            timestamp = message.getTimestampMillis();
                        }
                    }
                    if (timestamp == 0) timestamp = System.currentTimeMillis();
                    SmsProcessor.handle(appContext, body.toString(), sender, timestamp, true);
                } catch (Throwable ignored) {
                    // 广播里不抛异常，避免系统判 ANR
                } finally {
                    pendingResult.finish();
                }
            }
        }).start();
    }
}
