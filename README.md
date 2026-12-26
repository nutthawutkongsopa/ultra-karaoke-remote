# Ultra Karaoke Remote

แอป Android สำหรับคุม [Ultra Karaoke](https://github.com/nutthawutkongsopa/ultra-karaoke) จากมือถือผ่าน Wi-Fi ในบ้าน

- ค้นหาเพลงในคลังและ YouTube แล้วเพิ่มเข้าคิว
- จัดคิว: ลำดับ คีย์ โปรไฟล์มิกเซอร์ และช่วงที่เล่นในเมดเลย์
- คุมการเล่น: คีย์ เทมโป เสียงร้อง ระดับเสียง
- ซินธ์มิกเซอร์และโปรไฟล์
- เมดเลย์ จังหวะ และท่อนส่ง

ใช้กับ Android 8 ขึ้นไป และ Ultra Karaoke 0.18.0 ขึ้นไป

## ติดตั้ง

เปิด[หน้า release](https://github.com/nutthawutkongsopa/ultra-karaoke-remote/releases/latest)บนมือถือ โหลด `ultra-karaoke-remote.apk` แล้วเปิดไฟล์ ถ้า Android ถาม ให้อนุญาตให้ติดตั้งแอปจากเบราว์เซอร์ที่ใช้โหลด

## เชื่อมต่อ

1. ที่เครื่องคาราโอเกะ: F12 › รีโมต ติ๊กเปิดใช้ แล้วกดบันทึก จะเห็น PIN 6 หลัก
2. ที่มือถือซึ่งอยู่ Wi-Fi เดียวกัน: เลือกเครื่องที่แอปหาเจอ แล้วใส่ PIN ถ้าไม่เจอให้ใส่ที่อยู่ที่หน้ารีโมตแสดงไว้

ใช้พอร์ต 47810 (TCP และ UDP) ข้อมูลไม่ได้เข้ารหัส ให้ใช้เฉพาะเครือข่ายที่ไว้ใจได้

## Build

ต้องมี JDK 17 และ Android SDK 36

```sh
./gradlew testDebugUnitTest assembleRelease
```

ได้ไฟล์ที่ `app/build/outputs/apk/release/app-release.apk` ซึ่งเซ็นด้วย debug key ของเครื่องที่ build (ลงทับ APK จากหน้า release ไม่ได้ ต้องถอนก่อน)

ข้อความที่แอปคุยกับโปรแกรมอยู่ใน `Link.kt` อีกฝั่งคือ `src/remote.rs` และ `src/app/remote.rs` ของ Ultra Karaoke ถ้าแก้จนรุ่นเก่าใช้ด้วยกันไม่ได้ ให้เพิ่มเลข `PROTOCOL` ทั้งสองฝั่ง

## License

MIT
