# 基于SpringBoot+Vue的家政服务派单与人员信用管理系统

**项目编号** `NEW-031`  
**技术栈** Spring Boot / Vue / MySQL

需要源码、SQL 或配套资料，请通过[领取说明](https://github.com/shiyecoder/project-showcase/blob/main/GET-PROJECT.md)里的微信或抖音联系，发送「领取项目 NEW-031，基于SpringBoot+Vue的家政服务派单与人员信用管理系统」。具体材料以回复为准。

## 项目简介

建立阿姨档案与信用分体系，按技能、档期、距离派单，服务后双向评价，信用分影响派单优先级，投诉与爽约自动扣分并留痕。

家政中介靠微信群派单，阿姨的档期、擅长的活、被投诉过几次全靠中介记。客户换阿姨频繁，双方都不满意，中介也说不清问题出在哪。

#### 适用角色

- **客户**　下单、选择服务类型、评价与投诉。
- **阿姨**　接单、上下户打卡、查看收入。
- **派单员**　匹配阿姨、处理换人、协调时间。
- **管理员**　档案审核、信用规则、结算。

#### 核心功能

**派单**

- **智能推荐**　按技能匹配度、档期、距离、信用分排序。
- **人工指派**　派单员可强制指派并说明。
- **换人**　客户不满意可换，记录原因。

**履约**

- **上下户打卡**　定位校验，超距标记异常。
- **服务拍照**　前后对比照可选上传。
- **超时提醒**　服务超时 30 分钟提醒客户确认。

**信用体系**

- **评分规则**　好评 +2，差评 -5，投诉 -10，爽约 -15。
- **暂停派单**　低于 60 分自动暂停。
- **申诉**　阿姨可对扣分申诉，管理员复核。

#### 业务流程与规则

**核心业务流程**

阿姨提交资料与健康证，审核后上架并维护档期。派单员按技能、档期、距离与信用分推荐阿姨。阿姨接单，上户与离户打卡记录实际工时。服务完成客户评价，投诉进入处理流程。按月结算，信用分低于阈值暂停派单。

**关键业务规则**

信用分低于 60 分的阿姨不可被派单。同一阿姨同一时段只能有一个服务中订单。上下户打卡距离地址超过 500 米标记异常需说明。投诉未处理完成前，该阿姨暂停接新单。

#### 系统设计

- **分层约定**　Controller 只做参数校验与协议转换，业务规则全部落在 Service，Mapper 只负责数据访问。跨表事务在 Service 层用 @Transactional 声明，禁止在 Controller 中开启事务。

#### 业务数据

- **阿姨档案**　相关记录包括姓名、电话、技能标签、健康证、从业年限、信用分、可派单、服务中、暂停。
- **档期**　相关记录包括阿姨、日期、开始、结束、空闲、已约。
- **服务订单**　相关记录包括订单号、客户、阿姨、服务类型、时长小时、地址、金额。
- **上下户打卡**　相关记录包括订单、上户时间、离户时间、打卡定位、实际工时。
- **信用变动**　相关记录包括阿姨、好评加分、差评扣分、投诉扣分、爽约扣分、分值变动、原因、变动后分值。

#### 技术栈与数据关联

案例采用 Spring Boot、MyBatis-Plus、Vue 3、Element Plus 和 MySQL。前端按角色提供操作页面、详情和查询入口，后端集中处理数据校验和业务状态，数据库保存流程各阶段产生的记录。阅读项目时可以先用阿姨档案、档期、服务订单定位核心数据，再对照页面操作前后的记录变化。查看业务页面时，可以把当前状态、提交人和处理结果放在一起核对。同一条记录从办理页面进入汇总查询之后，可以继续按对应业务条件回查详情，便于解释统计结果来自哪些操作。

## 界面截图

[![项目界面 1](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/01.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/01.jpg)
[![项目界面 2](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/02.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/02.jpg)

[![项目界面 3](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/03.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/03.jpg)
[![项目界面 4](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/04.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/04.jpg)

[![项目界面 5](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/05.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/05.jpg)
[![项目界面 6](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/06.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/06.jpg)

[![项目界面 7](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/07.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/07.jpg)
[![项目界面 8](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/08.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/08.jpg)

[![项目界面 9](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/09.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/09.jpg)
[![项目界面 10](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/10.jpg)](https://raw.githubusercontent.com/shiyecoder/project-showcase/5ad9983a76d435fe94f93edc072fbd6611e673f4/assets/project-details/new-031/10.jpg)

### 功能要点

- 派单

- 履约

- 信用体系

### 演示视频

原项目包含演示视频。联系时发送「领取项目 NEW-031」，可一并询问对应视频。

[返回项目总目录](https://github.com/shiyecoder/project-showcase)
