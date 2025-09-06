package com.example.meeting.screen;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.RequiresPermission;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.meeting.R;
import com.example.meeting.databinding.ActivityRecordingScrenBinding;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class RecordingScreen extends AppCompatActivity {

    private ActivityRecordingScrenBinding binding;
    private boolean isRecording = false;
    private File wavFile;
    private AudioRecord audioRecord;

    private final int sampleRate = 16000; // Good for speech recognition
    private final int channelConfig = AudioFormat.CHANNEL_IN_MONO;
    private final int audioFormat = AudioFormat.ENCODING_PCM_16BIT;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRecordingScrenBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        wavFile = new File(downloads, "recording.wav");

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO}, 101);
        }

        binding.btnStart.setOnClickListener(v -> startRecording());
        binding.btnStop.setOnClickListener(v -> stopRecording());
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private void startRecording() {
        int bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat);
        audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                bufferSize
        );

        byte[] audioData = new byte[bufferSize];
        isRecording = true;
        audioRecord.startRecording();

        new Thread(() -> {
            try (FileOutputStream fos = new FileOutputStream(wavFile)) {
                // Write empty WAV header for now
                byte[] header = new byte[44];
                fos.write(header);

                int totalAudioLen = 0;
                while (isRecording) {
                    int read = audioRecord.read(audioData, 0, audioData.length);
                    if (read > 0) {
                        fos.write(audioData, 0, read);
                        totalAudioLen += read;
                    }
                }

                // Now update WAV header with correct sizes
                writeWavHeader(totalAudioLen);

            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();

        Toast.makeText(this, "Recording started", Toast.LENGTH_SHORT).show();
    }

    private void stopRecording() {
        isRecording = false;
        if (audioRecord != null) {
            audioRecord.stop();
            audioRecord.release();
            audioRecord = null;
        }
        Toast.makeText(this, "Recording stopped", Toast.LENGTH_SHORT).show();
        Log.d("path>>>", wavFile.getAbsolutePath());
    }

    private void writeWavHeader(int totalAudioLen) {
        int channels = 1;
        int byteRate = 16 * sampleRate * channels / 8;
        int totalDataLen = totalAudioLen + 36;

        byte[] header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".getBytes())
                .putInt(totalDataLen)
                .put("WAVE".getBytes())
                .put("fmt ".getBytes())
                .putInt(16) // Sub-chunk size
                .putShort((short) 1) // PCM
                .putShort((short) channels)
                .putInt(sampleRate)
                .putInt(byteRate)
                .putShort((short) (channels * 16 / 8)) // Block align
                .putShort((short) 16) // Bits per sample
                .put("data".getBytes())
                .putInt(totalAudioLen)
                .array();

        try (RandomAccessFile raf = new RandomAccessFile(wavFile, "rw")) {
            raf.seek(0);
            raf.write(header);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
