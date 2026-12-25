# 墨弈 InkGo

为 iReader Air 3 Pro 设计的 Android 同屏双人围棋。黑白两方在同一台设备上轮流落子，棋局保存在本机，断网也能下棋。

[下载安装包](https://online-go.drcjm.com/inkgo/) · [版本清单](https://online-go.drcjm.com/inkgo/version.json)

<img src="docs/game.png" width="450" alt="Android 14 模拟器中的 19 路棋盘">

## 对弈

- 点右上角「新对局」，选择 9、13 或 19 路，黑贴 0、6.5 或 7.5 目。新局会替换当前棋局。
- 默认先点交叉点预览，十字表示待落子位置，再点同一位置或按「落子」确认。小圆环标记上一手。右上角设置可以关闭落子确认和坐标。
- 支持提子、悔棋、停一手和认输。禁止自杀和落子后重现历史盘面（全局同形）。停一手不受同形限制。
- 双方连续停一手后进入数目。点棋子标记整串死子，再点可取消。按中国数子法统计活子和仅由一方围住的空点，以双方总分差显示胜负，白方分数包含贴目。死活由双方确认，双活等特殊情况需要核对。点「继续对弈」会撤销最后两次停一手及死子标记。
- 仅自动保存当前一局。退出再打开可以续下，卸载会清除本地数据。

## 更新

应用启动时从 HTTPS 版本清单检查版本，设置中可关闭或手动检查。仅当远端 versionCode 更大时提示更新。用户同意后，从同一站点下载 APK，校验文件大小、SHA-256、包名、版本与签名证书，再交给系统安装器。首次更新时可能需要允许墨弈安装应用。自动检查失败不会打断对局。

## 开发

使用 JDK 17、Android SDK Platform 35 和 Build Tools 34.0.0。目标为 Android 14（API 34），最低 Android 10（API 29）。设置 ANDROID_HOME 或在本地 local.properties 中指定 sdk.dir。

```sh
./tests/run.sh
./gradlew assembleDebug lintRelease
```

纯 Java 测试覆盖提子、打劫、禁入点、悔棋、终局、死子标记、数目和棋局序列化。界面和安装流程在 1440 × 1920 的 Android 14 模拟器上验证。阅读器的刷新、残影与安装权限仍需真机确认。

## 发布

1. 提高 app/build.gradle 中的 versionCode 和 versionName，更新 release/notes.txt。
2. 使用原签名密钥。默认从 ~/.config/inkgo/ 读取 release.p12 和 password，别名为 inkgo。可以设置 INKGO_SIGNING_DIR 指向专用目录。密钥与口令应单独备份，不要提交到 Git 或放入网站目录。
3. 运行以下命令，生成签名包、下载页和清单。

```sh
./tests/run.sh
./gradlew assembleRelease lintRelease
python3 release/package.py
```

4. 用 Android SDK 的 apksigner verify --print-certs 验证 APK。首版证书 SHA-256 为 `fe71b5a0758268cbb96afae00fb652c95601b27e577b7a7a0b9160fb74ce1f57`。
5. 只发布 build/site/ 下本版的 APK、index.html 和 version.json 到站点 /inkgo/。先上传带版本号的 APK，确认公网下载和摘要，再替换下载页，最后原子替换 version.json。保留旧 APK 供尚未完成的下载使用。不要覆盖站点根目录的观战服务。
