# Гал тогоо: Galaxy Tab E (SM-T375S)-ийн нүүр дэлгэц

Гал тогооны таблетад зориулсан хөнгөн нүүр апп. Дээр нь цаг, Google хайлт, YouTube, Интернэт л байна.
Арын дэвсгэр нь таблетын өөрийнх нь ханын зураг.

| Юу | Яаж ажилладаг |
|---|---|
| Google-ээс хайх | Бичээд эсвэл микрофон дараад хайна. `hool.mn` гэх мэт хаяг бичвэл тэр сайт шууд нээгдэнэ |
| YouTube | `m.youtube.com`-ийг Samsung Internet хөтчөөр, байгаа табд нь нээнэ (таблетын хуучин YouTube апп ажиллахаа больсон) |
| Интернэт | Samsung Internet хөтчийг сүүлд үзэж байсан хуудастай нь нээнэ |
| Цаг дээр удаан дарах | Таблетын бусад бүх апп-ын жагсаалт гарна (Settings, Camera г.м.) |

## Wi-Fi

Таблет асаад гэрийн Wi-Fi-ийн удаан 2.4 ГГц хэсэгт орох нь олонтаа бөгөөд бичлэг тоглож байх хооронд тэндээ үлддэг.
Нэг газар хэмжихэд 2.4 ГГц дээр 0.3–0.6 Мбит/с, 5 ГГц дээр 93–95 Мбит/с байсан.

Тиймээс нүүр дэлгэц таблетыг 2.4 ГГц дээр байхыг харвал 5 ГГц рүү шилжүүлнэ (`FastWifi.java`). Энэ үед холболт
5–9 секунд тасарна. 20 секундэд 5 ГГц олдохгүй бол 2.4 ГГц рүүгээ буцаж, 12 цагийн дотор дахин оролдохгүй.

## Samsung-ийн хуучин нүүр рүү буцаах

Settings → Applications → Default applications → Home screen → **TouchWiz home**.

## Дахин бүтээх

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1 -Tools <хэрэгслийн хавтас>
..\tools\platform-tools\adb.exe install -r galtogoo-home.apk
```

`adb.exe`-г https://developer.android.com/tools/releases/platform-tools хаягаас татаж, үндсэн хавтасны `tools\` дотор задална.

Хэрэгслийн хавтсанд дараах файлууд байх ёстой:

| Файл | Эх сурвалж |
|---|---|
| `jdk\jdk-17...\` (задалсан) | https://adoptium.net (Temurin JDK 17, Windows x64 zip) |
| `aapt2\aapt2.jar` | https://dl.google.com/dl/android/maven2/com/android/tools/build/aapt2/8.2.2-10154469/aapt2-8.2.2-10154469-windows.jar |
| `r8\r8.jar` | https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.2.42/r8-8.2.42.jar |
| `apksig\apksig.jar` | https://dl.google.com/dl/android/maven2/com/android/tools/build/apksig/8.2.2/apksig-8.2.2.jar |
| `api\android23.jar` | https://repo1.maven.org/maven2/org/robolectric/android-all/6.0.1_r3-robolectric-r1/android-all-6.0.1_r3-robolectric-r1.jar |

`signing.p12` нь зөвхөн энэ апп-ын гарын үсэг бөгөөд GitHub дээр байхгүй, зөвхөн бүтээсэн компьютерт бий.
Файл байхгүй бол `build.ps1` шинийг үүсгэнэ. Тэр үед шинэ хувилбар суулгахын өмнө таблет дээрх хуучныг нь эхлээд устгана.
