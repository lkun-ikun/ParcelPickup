package com.parcel.pickup;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

public class AddActivity extends Activity {

    private EditText smsInput;
    private EditText stationInput;
    private EditText codeInput;
    private EditText locationInput;
    private EditText companyInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add);

        smsInput = findViewById(R.id.sms);
        stationInput = findViewById(R.id.station);
        codeInput = findViewById(R.id.code);
        locationInput = findViewById(R.id.location);
        companyInput = findViewById(R.id.company);

        findViewById(R.id.back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.parse).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                parseSms();
            }
        });

        findViewById(R.id.save).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
    }

    private void parseSms() {
        String text = smsInput.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, "先粘贴一条取件短信", Toast.LENGTH_SHORT).show();
            return;
        }
        Parser.Result result = Parser.parse(text);
        stationInput.setText(result.station);
        codeInput.setText(result.code);
        locationInput.setText(result.location);
        companyInput.setText(result.company);
        Toast.makeText(this, result.hasCode() ? "识别完成，确认后保存" : "没识别到取件码，请手动填写",
                Toast.LENGTH_SHORT).show();
    }

    private void save() {
        String code = codeInput.getText().toString().trim();
        if (code.isEmpty()) {
            Toast.makeText(this, "请填写取件码", Toast.LENGTH_SHORT).show();
            codeInput.requestFocus();
            return;
        }

        Parcel parcel = new Parcel();
        String station = stationInput.getText().toString().trim();
        parcel.station = station.isEmpty() ? "快递驿站" : station;
        parcel.code = code;
        parcel.location = locationInput.getText().toString().trim();
        parcel.company = companyInput.getText().toString().trim();
        parcel.source = "手动";
        parcel.arrivedAt = System.currentTimeMillis();
        parcel.expiresAt = System.currentTimeMillis() + 24L * 3600 * 1000;
        parcel.status = "pending";
        parcel.createdAt = System.currentTimeMillis();

        long id = ParcelDb.get(this).insert(parcel);
        Toast.makeText(this, id == -1 ? "这条取件码已经存在" : "已添加", Toast.LENGTH_SHORT).show();
        finish();
    }
}
