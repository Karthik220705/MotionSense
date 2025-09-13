package com.example.teste;

import android.content.res.AssetFileDescriptor;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

import org.apache.commons.math3.filter.DefaultMeasurementModel;
import org.apache.commons.math3.filter.DefaultProcessModel;
import org.apache.commons.math3.filter.KalmanFilter;
import org.apache.commons.math3.filter.MeasurementModel;
import org.apache.commons.math3.filter.ProcessModel;
import org.apache.commons.math3.linear.Array2DRowRealMatrix;
import org.apache.commons.math3.linear.ArrayRealVector;
import org.apache.commons.math3.linear.RealMatrix;
import org.apache.commons.math3.linear.RealVector;
import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements SensorEventListener, TextToSpeech.OnInitListener {

    private static final String TAG = "ActivityTracker";
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private TextView rawXValue, rawYValue, rawZValue;
    private TextView filteredXValue, filteredYValue, filteredZValue;
    private TextView activityPrediction;

    // Kalman filters for each axis
    private KalmanFilter kalmanFilterX;
    private KalmanFilter kalmanFilterY;
    private KalmanFilter kalmanFilterZ;

    // Base noise values (initial values)
    private double baseQ = 0.01;  // Process noise (constant)
    private double baseR = 0.5;   // Measurement noise

    // TFLite model
    private Interpreter tflite;
    // Buffer for LSTM input data: 50 time steps with 3 features (x, y, z)
    private static final int WINDOW_SIZE = 50;
    private float[][][] accelerometerData = new float[1][WINDOW_SIZE][3];
    private int dataIndex = 0;

    // TextToSpeech
    private TextToSpeech textToSpeech;
    private Handler speechHandler;
    private Runnable speechRunnable;
    private String lastSpokenActivity = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize UI components
        rawXValue = findViewById(R.id.raw_x_value);
        rawYValue = findViewById(R.id.raw_y_value);
        rawZValue = findViewById(R.id.raw_z_value);
        filteredXValue = findViewById(R.id.filtered_x_value);
        filteredYValue = findViewById(R.id.filtered_y_value);
        filteredZValue = findViewById(R.id.filtered_z_value);
        activityPrediction = findViewById(R.id.activity_prediction);

        // Initialize sensor manager and accelerometer
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
        }
        if (accelerometer == null) {
            Log.e(TAG, "Accelerometer not available");
        }

        // Initialize Kalman filters using the method from your first code snippet
        initializeKalmanFilters(baseR);

        // Register sensor listener
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        }

        // Load TensorFlow Lite model
        try {
            Interpreter.Options options = new Interpreter.Options();
            options.setNumThreads(4);
            tflite = new Interpreter(loadModelFile(), options);
            Log.d(TAG, "TFLite model loaded successfully");
        } catch (IOException e) {
            Log.e(TAG, "Error loading TFLite model: " + e.getMessage());
            activityPrediction.setText("Predicted Activity: Model Load Failed");
            tflite = null;
        }

        // Initialize TextToSpeech
        textToSpeech = new TextToSpeech(this, this);

        // Set up periodic speech task (every 5 seconds)
        speechHandler = new Handler(Looper.getMainLooper());
        speechRunnable = new Runnable() {
            @Override
            public void run() {
                speakPredictedActivity();
                speechHandler.postDelayed(this, 5000);
            }
        };
    }

    // This method initializes the Kalman filters for each axis just like in your first code snippet.
    private void initializeKalmanFilters(double R) {
        RealMatrix A = new Array2DRowRealMatrix(new double[][]{{1.0}});
        RealMatrix B = new Array2DRowRealMatrix(new double[][]{{0.0}});
        RealMatrix H = new Array2DRowRealMatrix(new double[][]{{1.0}});
        RealMatrix Q = new Array2DRowRealMatrix(new double[][]{{baseQ}});
        RealMatrix RMatrix = new Array2DRowRealMatrix(new double[][]{{R}});
        RealVector x0 = new ArrayRealVector(new double[]{0.0});
        RealMatrix P0 = new Array2DRowRealMatrix(new double[][]{{1.0}});

        ProcessModel pm = new DefaultProcessModel(A, B, Q, x0, P0);
        MeasurementModel mm = new DefaultMeasurementModel(H, RMatrix);

        kalmanFilterX = new KalmanFilter(pm, mm);
        kalmanFilterY = new KalmanFilter(pm, mm);
        kalmanFilterZ = new KalmanFilter(pm, mm);
    }

    // Load TFLite model from assets
    private MappedByteBuffer loadModelFile() throws IOException {
        AssetFileDescriptor fileDescriptor = getAssets().openFd("activity_model_E_LSTM_2.tflite");
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        MappedByteBuffer buffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
        fileChannel.close();
        inputStream.close();
        fileDescriptor.close();
        return buffer;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
            float rawX = event.values[0];
            float rawY = event.values[1];
            float rawZ = event.values[2];

            // Update raw values on UI
            rawXValue.setText(String.format("Raw X: %.4f", rawX));
            rawYValue.setText(String.format("Raw Y: %.4f", rawY));
            rawZValue.setText(String.format("Raw Z: %.4f", rawZ));

            // Use the Kalman filter (same approach as in your first code)
            kalmanFilterX.predict();
            kalmanFilterX.correct(new ArrayRealVector(new double[]{rawX}));
            double filteredX = kalmanFilterX.getStateEstimation()[0];

            kalmanFilterY.predict();
            kalmanFilterY.correct(new ArrayRealVector(new double[]{rawY}));
            double filteredY = kalmanFilterY.getStateEstimation()[0];

            kalmanFilterZ.predict();
            kalmanFilterZ.correct(new ArrayRealVector(new double[]{rawZ}));
            double filteredZ = kalmanFilterZ.getStateEstimation()[0];

            // Update filtered values on UI
            filteredXValue.setText(String.format("Filtered X: %.4f", filteredX));
            filteredYValue.setText(String.format("Filtered Y: %.4f", filteredY));
            filteredZValue.setText(String.format("Filtered Z: %.4f", filteredZ));

            // Store filtered data for TFLite prediction
            storeDataForPrediction((float) filteredX, (float) filteredY, (float) filteredZ);
        }
    }

    // Store data into a buffer for prediction; when a full window is reached, run the model.
    private void storeDataForPrediction(float x, float y, float z) {
        accelerometerData[0][dataIndex][0] = x;
        accelerometerData[0][dataIndex][1] = y;
        accelerometerData[0][dataIndex][2] = z;
        dataIndex = (dataIndex + 1) % WINDOW_SIZE;

        if (dataIndex == 0 && tflite != null) {
            predictActivity();
        }
    }

    private void predictActivity() {
        // The model expects input shape [1, 50, 3]
        float[][][] input = accelerometerData;
        float[][] output = new float[1][4];  // Assuming 4 classes: Walking, Climbing Up, Climbing Down, Idle
        tflite.run(input, output);

        int activityIndex = getMaxIndex(output[0]);
        String[] activities = {"Walking", "Climbing Up", "Climbing Down", "Idle"};

        new Handler(Looper.getMainLooper()).post(() -> {
            String predicted = "Predicted Activity: " + activities[activityIndex];
            activityPrediction.setText(predicted);
        });
    }

    private int getMaxIndex(float[] array) {
        int index = 0;
        float max = array[0];
        for (int i = 1; i < array.length; i++) {
            if (array[i] > max) {
                max = array[i];
                index = i;
            }
        }
        return index;
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not used.
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        }
        speechHandler.post(speechRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        speechHandler.removeCallbacks(speechRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
        }
    }

    // TextToSpeech OnInitListener
    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            int result = textToSpeech.setLanguage(Locale.US);
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.e(TAG, "Language not supported");
            } else {
                Log.d(TAG, "TextToSpeech initialized successfully");
            }
        } else {
            Log.e(TAG, "TextToSpeech initialization failed");
        }
    }

    private void speakPredictedActivity() {
        if (textToSpeech != null && textToSpeech.isLanguageAvailable(Locale.US) >= 0) {
            String currentActivity = activityPrediction.getText().toString().replace("Predicted Activity: ", "");
            if (!currentActivity.equals(lastSpokenActivity) && !currentActivity.equals("N/A") && !currentActivity.equals("Model Error")) {
                textToSpeech.speak(currentActivity, TextToSpeech.QUEUE_FLUSH, null, null);
                lastSpokenActivity = currentActivity;
            }
        }
    }
}
