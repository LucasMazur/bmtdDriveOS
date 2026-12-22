package com.bmtd.driveos;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.nio.charset.Charset;
import java.util.ArrayDeque;
import java.util.UUID;

/** BLE ELM327 client compatible with Android 4.4 (API 19). */
public class ObdBleManager {
    public interface Listener {
        void onStatus(String status);
        void onValues(float speedKmh, float rpm, float coolantC, float voltage);
    }

    private static final UUID FFE0 = UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb");
    private static final UUID FFE1 = UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb");
    private static final UUID NUS_SERVICE = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e");
    private static final UUID NUS_RX = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e");
    private static final UUID NUS_TX = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e");
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private final Context context;
    private final BluetoothAdapter adapter;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic txCharacteristic;
    private BluetoothGattCharacteristic rxCharacteristic;
    private final ArrayDeque<String> commands = new ArrayDeque<>();
    private String currentCommand = "";
    private final StringBuilder responseBuffer = new StringBuilder();
    private boolean scanning;
    private boolean ready;
    private float speed = 0, rpm = 0, coolant = 0, voltage = 0;

    public ObdBleManager(Context context, Listener listener) {
        this.context = context.getApplicationContext();\n        this.adapter = BluetoothAdapter.getDefaultAdapter();
        this.listener = listener;
    }

    public void start() {
        if (adapter == null || !adapter.isEnabled()) {
            status("Bluetooth desligado ou indisponível");
            return;
        }
        if (scanning) return;
        status("Procurando adaptador OBD BLE…");
        scanning = true;
        handler.postDelayed(stopScanRunnable, 15000);
        adapter.startLeScan(scanCallback);
    }

    private final Runnable stopScanRunnable = new Runnable() {
        @Override public void run() {
            if (!scanning) return;
            scanning = false;
            adapter.stopLeScan(scanCallback);
            status("OBD BLE não encontrado — toque para tentar novamente");
        }
    };

    private final BluetoothAdapter.LeScanCallback scanCallback = new BluetoothAdapter.LeScanCallback() {
        @Override public void onLeScan(BluetoothDevice device, int rssi, byte[] scanRecord) {
            String name = device.getName();
            if (name == null) return;
            String n = name.toUpperCase(java.util.Locale.US);
            if (n.contains("ELM") || n.contains("OBD") || n.contains("VLINK") || n.contains("V-LINK")) {
                handler.removeCallbacks(stopScanRunnable);
                scanning = false;
                adapter.stopLeScan(scanCallback);
                status("Encontrado " + name + " — conectando…");
                gatt = device.connectGatt(context, false, gattCallback);
            }
        }
    };

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int statusCode, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                status("OBD conectado — descobrindo serviços");
                g.discoverServices();
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                ready = false;
                status("OBD desconectado");
            }
        }

        @Override public void onServicesDiscovered(BluetoothGatt g, int statusCode) {
            BluetoothGattService service = g.getService(FFE0);
            if (service != null) {
                txCharacteristic = service.getCharacteristic(FFE1);
                rxCharacteristic = txCharacteristic;
            } else {
                service = g.getService(NUS_SERVICE);
                if (service != null) {
                    rxCharacteristic = service.getCharacteristic(NUS_RX);
                    txCharacteristic = service.getCharacteristic(NUS_TX);
                }
            }
            if (txCharacteristic == null || rxCharacteristic == null) {
                status("BLE conectado, mas serviço ELM327 não reconhecido");
                return;
            }
            g.setCharacteristicNotification(txCharacteristic, true);
            BluetoothGattDescriptor descriptor = txCharacteristic.getDescriptor(CCCD);
            if (descriptor != null) {
                descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                g.writeDescriptor(descriptor);
            }
            handler.postDelayed(initializeRunnable, 700);
        }

        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic characteristic) {
            byte[] bytes = characteristic.getValue();
            if (bytes == null) return;
            String chunk = new String(bytes, Charset.forName("US-ASCII"));
            responseBuffer.append(chunk);
            if (responseBuffer.indexOf(">") >= 0) {
                String response = responseBuffer.toString();
                responseBuffer.setLength(0);
                processResponse(currentCommand, response);
                handler.postDelayed(commandRunnable, 180);
            }
        }

        @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic characteristic, int statusCode) { }
    };

    private final Runnable initializeRunnable = new Runnable() {
        @Override public void run() {
            commands.clear();
            commands.add("ATZ");
            commands.add("ATE0");
            commands.add("ATL0");
            commands.add("ATS0");
            commands.add("ATH0");
            commands.add("ATSP0");
            commands.add("ATRV");
            commands.add("010C");
            commands.add("010D");
            commands.add("0105");
            handler.post(commandRunnable);
        }
    };

    private final Runnable commandRunnable = new Runnable() {
        @Override public void run() {
            if (gatt == null || rxCharacteristic == null) return;
            if (commands.isEmpty()) {
                ready = true;
                status("OBD-II conectado • dados reais");
                commands.add("ATRV");
                commands.add("010C");
                commands.add("010D");
                commands.add("0105");
            }
            currentCommand = commands.poll();
            if (currentCommand == null) return;
            int properties = rxCharacteristic.getProperties();
            rxCharacteristic.setWriteType((properties & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                    ? BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    : BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            rxCharacteristic.setValue((currentCommand + "\r").getBytes(Charset.forName("US-ASCII")));
            boolean sent = gatt.writeCharacteristic(rxCharacteristic);
            if (!sent) handler.postDelayed(this, 500);
        }
    };

    private void processResponse(String command, String raw) {
        String data = raw.toUpperCase(java.util.Locale.US).replace(">", "").replace("\r", "").replace("\n", "").replace(" ", "");
        try {
            if ("010C".equals(command)) {
                int index = data.indexOf("410C");
                if (index >= 0 && data.length() >= index + 8) rpm = (Integer.parseInt(data.substring(index + 4, index + 6), 16) * 256 + Integer.parseInt(data.substring(index + 6, index + 8), 16)) / 4f;
            } else if ("010D".equals(command)) {
                int index = data.indexOf("410D");
                if (index >= 0 && data.length() >= index + 6) speed = Integer.parseInt(data.substring(index + 4, index + 6), 16);
            } else if ("0105".equals(command)) {
                int index = data.indexOf("4105");
                if (index >= 0 && data.length() >= index + 6) coolant = Integer.parseInt(data.substring(index + 4, index + 6), 16) - 40;
            } else if ("ATRV".equals(command)) {
                java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(\\d+\\.?\\d*)V").matcher(data);
                if (matcher.find()) voltage = Float.parseFloat(matcher.group(1));
            }
        } catch (Exception ignored) { }
        if (ready) handler.post(new Runnable() { @Override public void run() { listener.onValues(speed, rpm, coolant, voltage); } });
    }

    private void status(final String text) {
        if (listener != null) handler.post(new Runnable() { @Override public void run() { listener.onStatus(text); } });\n    }

    public void stop() {
        handler.removeCallbacks(stopScanRunnable);
        handler.removeCallbacks(initializeRunnable);
        handler.removeCallbacks(commandRunnable);
        if (scanning && adapter != null) adapter.stopLeScan(scanCallback);
        scanning = false;
        ready = false;
        if (gatt != null) {
            gatt.disconnect();
            gatt.close();
            gatt = null;
        }
    }
}
