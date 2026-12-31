# Dotlet 0.10.0 · 模型、数据与第三方声明

以下说明对应 GitHub 发行版 Dotlet.apk。源码的基础构建不含风险模型和企业黄页。所有识别结果仅供参考，模型会误判，号码和签名都不能验证身份。可在设置中关闭 AI 拦截，或在拦截箱恢复误拦短信。

## 一、TinyBERT 风险识别

基础模型和词表来自华为诺亚方舟实验室 Huawei Noah’s Ark Lab。Xiaoqi Jiao 等，TinyBERT: Distilling BERT for Natural Language Understanding，Findings of EMNLP 2020。
https://arxiv.org/abs/1909.10351
https://huggingface.co/huawei-noah/TinyBERT_4L_zh/tree/152bf15d86715b41dd89c1e03cf5664963d9b005

Dotlet 在中文四层模型上微调了分类器，导出 ONNX 并进行 INT8 权重量化。输出分为正常短信、商业营销和疑似诈骗。保留上游词表。TinyBERT 代码目录提供 Apache License 2.0，独立权重和词表页面未见单独的再分发许可。此处仅说明上游代码许可的范围。
https://github.com/huawei-noah/Pretrained-Language-Model/tree/master/TinyBERT

## 二、训练和评测数据

• 历史中文样本来自 hrwhisper/SpamMessage 的 data/带标签短信.txt，经过规范化、筛选、去重与分组。未见该数据集单独的许可声明。
https://github.com/hrwhisper/SpamMessage/tree/754d3a74c626770a8812b62563ae457832242ea1

• 风险模型还使用了 Abooooo 发布的 FGRC-SCD 合成短信及 Dotlet 自制模板。FGRC-SCD 基于 CCF23-EVAL 任务 6 的电信网络诈骗案件，数据集页面标注 MIT。MIT 许可文本见下文。
https://huggingface.co/datasets/Abooooo/FGRC-SCD/tree/3d11728c35baa9152d86bf2a7ea497ea4308f342

• 用途分类模型由 Dotlet 单独训练，使用合成模板和筛选后重新标注的历史训练样本，以单字、双字特征进行八分类。具体条数见仓库说明。

• 伪基站短信仅用于评测和排除测试集重叠。Cypher-Z/FBS_SMS_Dataset，Yiming Zhang, Baojun Liu, Chaoyi Lu, Zhou Li, Haixin Duan, Shuang Hao, Mingxuan Liu, Ying Liu, Dong Wang, Qiang Li. Lies in the Air: Characterizing Fake-base-station Spam Ecosystem in China. ACM CCS 2020.
https://github.com/Cypher-Z/FBS_SMS_Dataset
https://doi.org/10.1145/3372297.3417257

APK 不包含原始训练短信库或评测库。未使用用户手机收件箱训练。识别与筛选在设备上完成。

## 三、企业黄页

企业名称、公开服务号码及 PNG 图标来自 metowolf 和 vCards 贡献者。上游 package.json 标注 MIT。Dotlet 转换为离线索引，去除共享通道等不适合精确匹配的号码，保留原图。企业名称、商标与标识归各自权利人所有，仅作识别提示，不表示认证、合作或背书。上游项目许可不等于各企业单独授权。
https://github.com/metowolf/vCards/tree/e7ef22a06ddb712de92f00d043385d15c412e1ed

## 四、运行库和彩信

Microsoft ONNX Runtime Android 1.32.0，MIT。原始许可和完整第三方声明在 APK 的 assets/onnxruntime/ 及仓库 vendor/，应用设置也可阅读。
https://github.com/microsoft/onnxruntime/tree/v1.32.0

彩信 PDU 编解码源自 Android Open Source Project 的 com.google.android.mms（Android SDK sources 36.1）。保留各文件版权头，修改了命名空间、SDK 注解及输入限制。Apache License 2.0 全文见 APK 的 assets/mms/LICENSE 和仓库 vendor/mms/LICENSE。
https://android.googlesource.com/platform/frameworks/base/

## 五、使用范围

以上标注用于说明来源和修改，不代表已取得所有权利人的单独授权。各项许可仅适用于各自适用的部分。若有署名、授权或移除请求，请通过项目 Issues 联系，请勿上传私人短信或验证码。
https://github.com/Miaitiya/Dotlet/issues

## MIT License

Copyright (c) metowolf and vCards contributors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
