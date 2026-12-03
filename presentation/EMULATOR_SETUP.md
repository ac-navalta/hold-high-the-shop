# Two emulators, one laptop: demo setup

Yes, one laptop can run two Android emulators side by side. In the demo, Lesly (the lender) is on the left and Alexis (the borrower) is on the right. They're two separate phones signed in to two different UC accounts, so the panel watches a real exchange between them.

Do all of this the day before, on the laptop you'll present from, and do one full rehearsal on it.

## What the laptop needs

| | Comfortable | Works, with care |
|---|---|---|
| Memory (RAM) | 16 GB | 8 GB: give each emulator 1.5 GB and close everything else |
| Free disk | 20 GB | 8 GB, with internal storage set to 2 GB per emulator (step 1) |
| CPU | Virtualization turned on (Intel VT-x or AMD-V) | |
| Software | Latest Android Studio, and this project opening and building | |

On **Windows**, check that virtualization is on: Task Manager → Performance → CPU should say "Virtualization: Enabled". If it doesn't, turn on VT-x or SVM in the BIOS.

Then open "Turn Windows features on or off" and tick **Windows Hypervisor Platform**. Restart.

On **Apple silicon Macs**, this works out of the box. Use the arm64 system images.

## 1. Create two virtual devices

In Android Studio, open **Device Manager**, click **+**, then **Create Virtual Device**. Do this twice.

1. **Phone:** Pixel 7, or Pixel 6a if the laptop has 8 GB.
2. **System image:** API 35, the "Google Play" image (x86_64 on Windows and Intel, arm64 on Apple silicon). Download it the first time.
3. **Name:** call the first one `Lesly` and the second one `Alexis`. The name appears in each emulator's title bar, which helps on stage.
4. Under **Additional settings**:
   - **RAM:** 2048 MB (1536 MB on an 8 GB laptop).
   - **Internal storage:** 2048 MB. The default is much larger, and two emulators at the default can fill a laptop's disk (the "Not enough space to create userdata partition" error). 2 GB is plenty for the demo.
   - **Expanded storage (SD card):** None.
   - **Boot option:** Cold boot. Quick boot saves a snapshot of several GB per emulator.
   - **Graphics:** Hardware.
   - **Keyboard input:** enabled. It is by default, and it lets you type with the laptop keyboard.

## 2. Start both and install the app

1. In Device Manager, press **▶** on Lesly, wait for the home screen, then press **▶** on Alexis.
2. In the toolbar's device menu, choose **Select Multiple Devices…**, tick both emulators, and press **Run**. Android Studio builds the app and installs it on both.

To install from a terminal instead, first find each emulator's ID:

```bash
adb devices
```

The first emulator is usually `emulator-5554` and the second `emulator-5556`. Install on each one:

```bash
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
```

```bash
adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
```

Build on the laptop that has the team's `local.properties` (see `docs/FIREBASE_SETUP.md`, steps 4 and 6). Without it, the Gemini photo check is skipped. The vape title in the demo is still blocked, by the local rule filter.

## 3. First launch on each emulator

- **Notifications:** when Android asks to allow notifications, tap **Allow**. Act two depends on them. If you missed it, go to Settings → Apps → Hold High The Shop → Notifications.
- **Time zone:** Settings → System → Date & time → set to Manila, so meetup times and the countdown look right.
- **Network:** each emulator uses the laptop's internet. The app needs it, because the two "phones" talk through Firebase.

## 4. Accounts

You need two real UC student accounts, for example two teammates' `@students.uc-bcf.edu.ph` emails.

1. On **Alexis's** emulator, sign up with one account, using CITCS as the college. Open UC Outlook in the laptop's browser, click the verification link, then go back to the app. The market unlocks. Leave Alexis **signed in, on Home**.
2. On **Lesly's** emulator, sign up and verify the other account the same way. Leave Lesly **signed in, on Home**.
3. So the market doesn't look empty, post a few of the other listings from `docs/TEAM_DEMO_DATA.md` from other teammates' phones or accounts. Don't post Lesly's hub; she posts it live.

## 5. Put the photos and text in place

**Photos.** Drag an image file onto an emulator window and it's saved to that emulator's Downloads. Drop onto **Lesly's** emulator:

- a photo of a USB-C hub (the real one, if a teammate has one);
- any second photo, in case you have time to show the vape block live.

**Text.** The emulators share the laptop's clipboard. Keep a text file open with these lines, and copy and paste them during the demo instead of typing:

```text
Disposable Vape 5000 Puffs
USB-C 7-in-1 Laptop Hub (HDMI + Ethernet)
Great for thesis defense presentations and lab demos.
hi! pwede ko hiramin for my defense?
sure!
```

## 6. Arrange the screen

1. Plug the laptop into the projector and press **Win + P** → **Duplicate**, so the room sees exactly what you see. On a Mac: System Settings → Displays → Mirror.
2. Snap Lesly's window to the left half (**Win + ←**) and Alexis's to the right (**Win + →**). Each emulator scales to fit.
3. Turn on Do Not Disturb (Windows: Focus) so no laptop pop-ups appear mid-demo.
4. Plug in the charger and close other apps, especially browsers with many tabs. Keep only the deck open.
5. Switch between the deck and the emulators with **Alt + Tab**.

**On stage.** To reply from a notification, drag down from the top of the emulator's screen with the mouse. Use the inline reply box there.

## 7. Rehearse, then reset

Run the whole demo from `SCRIPT.md` once on this laptop. Afterwards, put everything back the way the demo expects it:

- **Listing:** when Lesly confirms the return, choose **Pause listing** rather than **Keep listed**, so the rehearsal hub leaves the market. Then on the day, Lesly posts a fresh one live.
- **Chats:** finished chats close and move to Completed by themselves.

## On the day

- Start both emulators 15 minutes before you present, not earlier. Check that each shows the app where the script expects it.
- Test the venue internet on the laptop. Have a phone hotspot ready as a backup.
- If an emulator misbehaves on stage, don't fix it live. The narrator switches to the deck's backup slides ("The same story, frame by frame") and carries on from the same point.

## Troubleshooting

| What happens | Fix |
|---|---|
| The emulator won't start and mentions a hypervisor or HAXM | Turn on Windows Hypervisor Platform (see above) and virtualization in the BIOS. |
| Both run, but everything is slow | Lower each emulator's RAM to 1536 MB, close other apps, and make sure Graphics is set to Hardware. |
| The second emulator freezes the laptop | Run Lesly on the emulator and Alexis on a real phone. Mirror the phone with [scrcpy](https://github.com/Genymobile/scrcpy) (free, over USB) and snap its window to the right. |
| "Not enough space to create userdata partition" | Edit the device, set Internal storage to 2048 MB and SD card to None, then Wipe Data and start it again. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Uninstall the app from that emulator first, then install again. |
| No notifications arrive | Allow notifications for the app (step 3), and check the other emulator is online. |
| The app shows the offline banner | Check the laptop's internet. In the emulator, turn Wi-Fi off and on in the quick settings. |
| Times look wrong | Set the emulator's time zone to Manila and turn on automatic time. |
