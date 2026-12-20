# GPSLogger Adaptive 2 · Android 测试版

独立包名 `com.mendhak.gpslogger.adaptive`。测试版只改动采集策略，没有增加云端服务、位置上传或新的运行时权限。沿用 GPSLogger 的文件与上传设置。CI 使用临时调试签名，测试版跨构建可能无法覆盖安装。请先把 GPX 导出到应用目录之外。原版可以保留。

## 使用

在「性能」打开自适应运动记录并选择模式，停止再开始记录。自适应关闭后使用原来的固定间隔与显著运动选项。以下均为主动采样的目标间隔。系统休眠、定位耗时、权限、精度和距离过滤都会改变实际写入间隔。开启被动记录可能带来额外点。

| 模式 | 移动中 | 估计步行 | 估计跑步 | 估计骑行 | 估计乘车 |
| --- | --- | --- | --- | --- | --- |
| 均衡（默认） | 10 s | 15 s | 10 s | 5 s | 10 s |
| 省电 | 30 s | 30 s | 30 s | 30 s | 30 s |
| 精细 | 5 s | 5 s | 5 s | 5 s | 5 s |

精细模式移动时保持定位，省电模式在两次定位之间释放定位。未知状态 60 秒。静止且成功注册唤醒传感器时 15 分钟，否则静止时 2 分钟。无可信静止证据时退回未知。充电解除省电限制，未充电且系统省电或电量 ≤20% 时，移动间隔至少 60 秒，系统退出省电且电量 ≥25% 后恢复。电量在采样、唤醒或超时时检查，间隔至少一分钟。

## 参考与取舍

| 实现依据 | 本版采用的机制 | 自定参数和差异 |
| --- | --- | --- |
| [OwnTracks Android 定位模式](https://owntracks.org/booklet/features/location/#android) | 移动与低频分档，文档给出 10 秒和 15 分钟 | 分档在本机动态切换。15 分钟只在静止且能硬件唤醒时采用，定位提供方仍由 GPSLogger 配置 |
| [OwnTracks 显著运动监听源码](https://github.com/owntracks/android/blob/c95c57dab1e7e5463a0536bf1011f8c2255d8663/project/app/src/main/java/org/owntracks/android/services/SignificantMotionSensor.kt) | 一次性唤醒、检查注册结果、退出释放监听 | 本版只在静止阶段注册，成功后暂停加速度计，离开静止再恢复，防止重复启动已进行的定位 |
| [Traccar Android 位置筛选源码](https://github.com/traccar/traccar-client-android/blob/190ad19ac86941b3492d4c18d20269749f8a1cd8/app/src/main/java/org/traccar/client/PositionProvider.kt) | 方向变化可提前接受已送达的点 | 处理正北跨界。两点均有方向、速度 ≥1.5 m/s、可用的方向误差 ≤20°、间隔 ≥3 秒、转角 ≥35°、位移 ≥12 米且不小于两点精度半径之和。仍尊重用户距离过滤。不会单独启动 GPS，均衡模式定位关闭期间无法补拐角 |
| [Android 定位耗电指南](https://developer.android.com/develop/sensors-and-location/location/battery/optimize) | 限定单次搜索持续时间 | 自适应普通搜索最长 30 秒，节电或失败后 15 秒，用户设更短时优先。超过上限可能影响冷启动和长时间最佳精度搜索 |

这些项目提供设计参考，没有提供本机分类准确率或节电保证。以下阈值是待校准的工程参数。只在本地按速度估计运动方式，速度低于 0.55 m/s 并且有静止证据持续至少 90 秒时进入静止。其余以 2.3、4.5、9 m/s 分界。快速运动先显示移动中，再用连续观测确认类别。手持震动、慢车、快跑、地铁和信号漂移可能误判。加速度只参与活动检测。没有可靠速度时根据位移及定位误差判断。连续失败时主动采样的等待下限为 15、30、60、120、240、300 秒，合格主动定位或从静止唤醒后解除。常规主动定位会排除超过 15 秒的缓存点。

## 验收

进入「性能」查看本次记录统计快照。唤醒为运动恢复请求次数，超时为搜索绝对时限触发次数，过期为时间窗口外的常规主动回调数，转弯补点为提前通过时间门限的转角点，距离过滤为未达到自定距离的次数。统计不含坐标，退出记录后清空。

1. 静置 3 分钟后锁屏出门。记录状态改变耗时、首个有效点时间及唤醒次数。
2. 同一路线步行，包含直角、停留和折返。比较三档的 GPX 最大点间隔、转弯遗漏、静止漂移距离。
3. 回室内观察超时次数和重试间隔。位置恢复后应退出重试。比较两天相似使用时长、屏幕时间及外出时长下的整机掉电。
4. 仅通过合成序列和构建检查不能验证硬件唤醒、真实耗电或具体机型兼容性。测试时暂停另一个记录器以减少干扰。

## 本地回归

```sh
J=gpslogger/src/main/java/com/mendhak/gpslogger
javac -d /tmp/motion "$J/MotionPolicy.java" "$J/SamplingPolicy.java" checks/MotionCheck.java
java -cp /tmp/motion com.mendhak.gpslogger.MotionCheck
bash gradlew :gpslogger:assembleDebug --no-configuration-cache
```
