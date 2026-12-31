# Dotlet

[![下载最新版 APK](docs/download.svg)](https://github.com/Miaitiya/Dotlet/releases/latest/download/Dotlet.apk)

[版本说明与校验文件](https://github.com/Miaitiya/Dotlet/releases/latest) · Android 10+ · arm64-v8a / x86_64

**安装提示**　公开版使用独立签名，无法直接覆盖自用版或其他签名的编译版。卸载旧版可能丢失应用内设置和手动分类，请先确认数据已妥善保留。

一款为折叠屏做的 Android 短信应用。合上手机时单栏阅读，展开后左边选会话，右边看消息。

起因是我把 Galaxy Z Fold8 从国行系统刷到了台版，想把一些习惯的本地功能找回来。最初折腾的是来电识别，后来越做越好奇，能不能让短信应用在手机上自己分清验证码、快递和营销消息？这个仓库记录了我和 Codex 一起做到 0.9.9 的过程。

<img src="docs/categories8.png" width="65%" alt="展开时的深色双栏和分类菜单"> <img src="docs/covermenu8.png" width="31%" alt="合上时的浅色单栏和分类菜单">

*截图来自 0.9.8 模拟器，使用合成消息。0.9.9 补上了发件人判断，减少企业短信混入个人消息的情况。*

## 日常使用

- 支持短信、彩信、双卡选卡、通知快捷回复、定时发送和回收站。实际收发依赖系统权限与运营商配置。
- 点「收信箱 ▾」按用途筛选。同一个号码发来的登录码和扣款短信可以分开查看。长按气泡可[纠正单条消息的分类](docs/change8.png)。
- 验证码和取件码支持提取与复制。实时通知的呈现取决于系统版本和设备设置。
- 号码黑白名单、自定义关键词和内置规则在本机运行。命中拦截时，消息留在拦截箱，应用不发普通来信通知。仅被分类为营销不会自动拦截。

## 公开版和自用版的区别

公开版带有一个用 3,256 条合成样本重新训练的八分类模型。模型使用单字和双字特征，配合发件人、验证码和取件码等规则。分类可能出错，企业签名也不能证明发送者身份。

自用版还尝试了 TinyBERT 风险识别和企业黄页。仓库保留实现代码，未附带私用风险模型、词表、历史训练库、黄页号码表或企业图标。缺少对应资源时，相关开关会停用。公开版仍能使用规则拦截和八分类。安装包见页面顶部。

这是个人实验项目。建议先在模拟器里试用，特别是默认短信、双卡和彩信功能。开源依赖和资源来源见 [NOTICE](NOTICE.md)。本项目暂未为原创代码指定开源许可证。

## 本地构建

在 Windows 上使用 Python 3.12、Android SDK Platform 36、Build Tools 36.0.0 和 Android Studio 自带的 JBR。非默认安装路径请设置 `ANDROID_HOME` 和 `JBR_HOME`。

```powershell
python build.py
.\test.ps1
```

首次构建会从 Maven Central 获取 ONNX Runtime Android 1.32.0 并校验 SHA-256。也可以预先将对应 AAR 放到 `vendor/`。构建输出为 `build/v8/Dotlet-0.9.9.apk`。脚本默认生成本机调试签名，请勿用于正式分发。签名不同的 APK 不能直接覆盖安装。

## 复现分类实验

仓库已包含公开版模型。只在需要重训时执行以下命令。

```powershell
python -m pip install numpy
python training/train.py
.\test.ps1
```

[训练脚本](training/train.py) 从[短语模板](training/seeds.txt)组合样本，去重后训练并量化权重。[评测结果](training/metrics.json)包含纯模型的混淆矩阵。测试文本由人工构造，和训练模板可能很相似，不能代表真实收件箱准确率。欢迎用改写过的虚构例子描述误判，请勿贴出私人号码、真实验证码或短信原文。
