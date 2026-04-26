package com.example.offloadingapp;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.*;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.net.URL;

import okhttp3.*;

public class MainActivity extends AppCompatActivity {

    private static final int PICK_IMAGE = 1;
    Uri imageUri;
    ImageView imageView;
    TextView resultText;

    // 🔥 CHANGE THIS TO YOUR LAPTOP IP
    String BASE_URL = "http://192.168.137.110:8000/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Button selectBtn = findViewById(R.id.selectBtn);
        Button uploadBtn = findViewById(R.id.uploadBtn);
        imageView = findViewById(R.id.imageView);
        resultText = findViewById(R.id.resultText);

        checkPermission();

        selectBtn.setOnClickListener(v -> openGallery());
        uploadBtn.setOnClickListener(v -> uploadImage());
    }

    // ✅ Permission handling
    private void checkPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES}, 1);
            }
        } else {
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
            }
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_IMAGE && resultCode == Activity.RESULT_OK && data != null) {
            imageUri = data.getData();
            imageView.setImageURI(imageUri);
        }
    }

    private void uploadImage() {
        if (imageUri == null) {
            Toast.makeText(this, "Select image first", Toast.LENGTH_SHORT).show();
            return;
        }

        resultText.setText("⚡ Processing...\n⏳ Please wait...");

        String path = FileUtils.getPath(this, imageUri);

        if (path == null) {
            resultText.setText("❌ Unable to read file");
            return;
        }

        File file = new File(path);

        // 🔥 Lower threshold so cloud triggers
        if (file.length() < 100000) {
            resultText.setText("✅ Processed Locally (Small File)");
            return;
        }

        OkHttpClient client = new OkHttpClient();

        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", file.getName(),
                        RequestBody.create(file, MediaType.parse("image/*")))
                .build();

        Request request = new Request.Builder()
                .url(BASE_URL + "process")
                .post(requestBody)
                .build();

        new Thread(() -> {
            try {
                Response response = client.newCall(request).execute();

                if (response.isSuccessful()) {
                    String result = response.body().string();

                    JSONObject json = new JSONObject(result);
                    String filePath = json.getString("file");

                    String imageUrl = BASE_URL + filePath;

                    runOnUiThread(() -> resultText.setText("☁️ Cloud Processing Done"));

                    // 🔥 Load processed image
                    loadImageFromUrl(imageUrl);

                } else {
                    runOnUiThread(() -> resultText.setText("❌ Server Error"));
                }

            } catch (Exception e) {
                runOnUiThread(() ->
                        resultText.setText("❌ Connection Failed\nCheck WiFi / IP"));
                e.printStackTrace();
            }
        }).start();
    }

    // 🔥 Function to load image from URL
    private void loadImageFromUrl(String imageUrl) {
        new Thread(() -> {
            try {
                InputStream in = new URL(imageUrl).openStream();
                Bitmap bitmap = BitmapFactory.decodeStream(in);

                runOnUiThread(() -> imageView.setImageBitmap(bitmap));

            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }
}