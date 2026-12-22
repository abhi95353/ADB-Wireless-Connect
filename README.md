# Wireless Android Debug

An IntelliJ IDEA / Android Studio plugin that switches a USB-connected Android device to wireless ADB and connects to it over Wi-Fi.

## Features

- Discovers `adb` from the project SDK (`local.properties`), `ANDROID_HOME` / `ANDROID_SDK_ROOT`, `PATH`, and common OS install locations
- Remembers a manually entered ADB path across IDE sessions
- Parses `adb devices` and treats only ready USB phones as setup devices
- Lets you choose a device when more than one USB phone is connected
- Runs `adb -s <serial> tcpip 5555`, then confirms the wireless endpoint is actually connected
- Executes ADB off the UI thread with timeouts, including paths that contain spaces

## Installation

1. Install the plugin in IntelliJ IDEA or Android Studio
2. Restart the IDE
3. Open **Tools > Connect Android Device Wirelessly**

## Usage

1. Put the computer and Android device on the same Wi-Fi network
2. Enable Developer Options and USB debugging on the device
3. Connect the device by USB and accept the debugging prompt
4. Run **Connect Android Device Wirelessly** and enter the device IP address
5. Unplug USB after the plugin confirms the wireless connection

If the device is already in TCP/IP mode on port 5555, you can proceed without USB and connect by IP.

## Requirements

- IntelliJ IDEA 2024.2+ or Android Studio Ladybug (2024.2.1)+
- Android SDK platform-tools (`adb`)
- Android device with USB debugging enabled
- Computer and device on the same Wi-Fi network

## Contributing

Contributions are welcome. Please open a pull request.

## License

This project is licensed under the MIT License. See the [LICENSE](LICENSE) file for details.
