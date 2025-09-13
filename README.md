# MotionSense
Accelerometer-Based Activity Recognition App

This Android application uses the device accelerometer, Kalman filtering, and a TensorFlow Lite LSTM model to recognize human activities in real-time. It predicts movements such as Walking, Climbing Up, Climbing Down, and Idle, and provides both visual output and voice feedback via Text-to-Speech (TTS).

✨ Features

📱 Real-time sensor data capture using the phone’s accelerometer.

🔍 Kalman filter to smooth noisy accelerometer readings.

🤖 LSTM-based TensorFlow Lite model for activity recognition.

🗣 Text-to-Speech integration for periodic voice updates of predicted activity.

📊 Live display of raw and filtered sensor values.

🛠 Tech Stack

Java (Android) – app logic and UI

TensorFlow Lite – activity recognition model

Apache Commons Math – Kalman filtering

Android Text-to-Speech (TTS) – audio feedback

🚶 Activities Recognized

Walking

Climbing Up

Climbing Down

Idle

📂 Project Structure

MainActivity.java – Sensor handling, Kalman filter, model inference, and TTS logic

activity_main.xml – UI layout for displaying raw/filtered values and predictions

activity_model_E_LSTM_2.tflite – Pre-trained activity recognition model

⚙️ How It Works

The accelerometer captures raw motion data (X, Y, Z axes).

A Kalman filter reduces sensor noise.

Filtered data is stored in a sliding window (50 timesteps × 3 features).

Data is fed into the TensorFlow Lite LSTM model for prediction.

The predicted activity is shown on-screen and announced via TTS every 5 seconds.
