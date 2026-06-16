# Java / Spring Boot 编码优雅规范

> 本规范用于约束 Codex / AI Agent / 人工开发在本项目中的代码风格。
> 目标不是“炫技”，而是让代码更清晰、更稳定、更容易维护。

---

## 1. 总体原则

### 1.1 优先写可维护代码，不写炫技代码

优先级如下：

```text
正确性 > 可读性 > 可维护性 > 性能优化 > 写法炫技
```

不要为了显得高级而滥用：

* Stream
* Optional
* 设计模式
* 反射
* 泛型
* 复杂抽象
* 过度封装

如果普通 `for` 循环更清楚，就使用普通 `for` 循环。

---

### 1.2 主流程要像目录一样清楚

业务方法推荐拆成几个清晰步骤：

```java
@Override
public Result handle(Request request) {
    validateRequest(request);

    DomainModel model = buildDomainModel(request);

    ExternalResponse response = callExternalApi(model);

    validateExternalResponse(response);

    return buildResult(response);
}
```

不要把参数校验、接口调用、异常处理、数据转换、业务判断全部堆在一个大方法里。

---

### 1.3 方法长度控制

建议：

* 普通业务方法：不超过 50 行
* 单个私有方法：不超过 30 行
* 如果一个方法里出现多个职责，应拆分
* 如果缩进超过 3 层，优先考虑提前返回或拆方法

不推荐：

```java
if (...) {
    if (...) {
        if (...) {
            // 大段业务逻辑
        }
    }
}
```

推荐：

```java
if (invalid) {
    return;
}

if (notAllowed) {
    throw new WotuValidateException("无权限操作");
}

// 主业务逻辑
```

---

## 2. 命名规范

### 2.1 命名要表达业务含义

不推荐：

```java
List<String> list;
Map<String, Object> map;
String data;
String temp;
String str;
```

推荐：

```java
List<AiTemplateCompanyDto> companyList;
Map<String, AiTemplateCompanyDto> companyMap;
String staffCode;
String companyCode;
```

---

### 2.2 布尔变量命名

推荐：

```java
boolean enabled;
boolean deleted;
boolean defaultTemplate;
boolean hasPermission;
boolean needRetry;
```

不推荐：

```java
boolean flag;
boolean status;
boolean check;
```

---

### 2.3 常量命名

魔法值必须抽成常量。

不推荐：

```java
if (response.getCode() == 200) {
    // ...
}
```

推荐：

```java
private static final int SUCCESS_CODE = 200;

if (Integer.valueOf(SUCCESS_CODE).equals(response.getCode())) {
    // ...
}
```

常见常量：

```java
private static final int SUCCESS_CODE = 200;
private static final int DEFAULT_PAGE_SIZE = 20;
private static final String QUERY_COMPANY_FAIL_MSG = "查询人员组织公司失败";
```

---

## 3. 参数校验规范

### 3.1 入参校验放在方法开头

推荐：

```java
private void validateQueryParam(String authorization, String staffCode) {
    if (StringUtils.isBlank(authorization)) {
        throw new WotuValidateException("Authorization不能为空");
    }
    if (StringUtils.isBlank(staffCode)) {
        throw new WotuValidateException("员工编码不能为空");
    }
}
```

不推荐在业务逻辑中间穿插大量参数校验。

---

### 3.2 字符串清洗使用统一方式

推荐：

```java
String staffCode = StringUtils.trimToNull(request.getStaffCode());
if (staffCode == null) {
    throw new WotuValidateException("员工编码不能为空");
}
```

或者：

```java
String companyCode = StringUtils.trimToNull(company.getCompanyCode());
if (companyCode == null) {
    continue;
}
```

避免重复写：

```java
if (str != null && !"".equals(str.trim())) {
    str = str.trim();
}
```

---

### 3.3 不要信任前端参数

后端必须做必要校验：

* 非空
* 长度
* 枚举范围
* 数值范围
* 权限
* 当前用户是否可以操作该数据

---

## 4. 异常处理规范

### 4.1 业务异常和系统异常要区分

业务异常：

```java
throw new WotuValidateException("模板名称不能为空");
```

系统异常：

```java
log.error("调用外部接口失败, staffCode={}", staffCode, e);
throw new WotuValidateException("系统繁忙，请稍后重试");
```

不要把底层异常信息直接暴露给前端。

---

### 4.2 catch 后必须处理

不允许：

```java
try {
    doSomething();
} catch (Exception e) {
}
```

推荐：

```java
try {
    doSomething();
} catch (Exception e) {
    log.error("处理失败, businessId={}", businessId, e);
    throw new WotuValidateException("处理失败，请稍后重试");
}
```

---

### 4.3 不要滥用 Exception

如果可以明确异常类型，优先捕获明确异常。

可以接受：

```java
try {
    response = feignClient.query(request);
} catch (Exception e) {
    log.error("调用外部接口失败, request={}", request, e);
    throw new WotuValidateException("调用外部接口失败，请稍后重试");
}
```

但不要在项目里随便：

```java
throw new RuntimeException(e);
```

---

## 5. 日志规范

### 5.1 日志必须带业务关键字段

推荐：

```java
log.warn("查询人员组织公司失败, staffCode={}, externalCode={}, message={}",
        staffCode, externalCode, errorMessage);
```

不推荐：

```java
log.warn("查询失败");
```

---

### 5.2 日志级别使用规范

```text
debug：调试信息，本地排查使用
info ：关键业务流程节点，不要太多
warn ：外部接口失败、参数异常、业务可恢复异常
error：系统异常、不可恢复异常、需要人工关注的问题
```

---

### 5.3 error 日志必须带异常对象

推荐：

```java
log.error("调用外部接口失败, staffCode={}", staffCode, e);
```

不推荐：

```java
log.error("调用外部接口失败: {}", e.getMessage());
```

---

## 6. 外部接口调用规范

### 6.1 Feign 调用要单独封装

推荐：

```java
private ExternalApiResponse<List<AiTemplateCompanyDto>> queryStaffCompany(
        String authorization,
        String staffCode
) {
    StaffCompanyQueryRequest request = new StaffCompanyQueryRequest();
    request.setCode(staffCode);

    try {
        return erpmSystemFeignClient.getOrgCompanyByStaff(authorization, request);
    } catch (Exception e) {
        log.error("查询人员组织公司失败, staffCode={}", staffCode, e);
        throw new WotuValidateException("查询人员组织公司失败，请稍后重试");
    }
}
```

主方法里不要直接堆 Feign 调用细节。

---

### 6.2 外部响应必须校验

推荐：

```java
private void validateResponse(ExternalApiResponse<?> response, String staffCode) {
    if (response != null && Integer.valueOf(SUCCESS_CODE).equals(response.getCode())) {
        return;
    }

    Integer externalCode = response == null ? null : response.getCode();
    String errorMessage = response == null ? null : response.getErrorMessage();

    log.warn("外部接口返回失败, staffCode={}, externalCode={}, message={}",
            staffCode, externalCode, errorMessage);

    throw new WotuValidateException(
            StringUtils.defaultIfBlank(errorMessage, "查询失败")
    );
}
```

不要默认外部接口一定返回成功。

---

### 6.3 不要直接信任外部返回数据

外部返回的数据必须做：

* null 判断
* 空字符串判断
* 必要字段 trim
* 重复数据处理
* 非法数据过滤

---

## 7. 集合处理规范

### 7.1 返回空集合，不返回 null

推荐：

```java
return Collections.emptyList();
```

或者：

```java
return new ArrayList<>();
```

不推荐：

```java
return null;
```

---

### 7.2 需要保序去重时使用 LinkedHashMap

推荐：

```java
Map<String, AiTemplateCompanyDto> companyMap = new LinkedHashMap<>();

for (AiTemplateCompanyDto company : companyList) {
    if (company == null) {
        continue;
    }

    String companyCode = StringUtils.trimToNull(company.getCompanyCode());
    if (companyCode == null) {
        continue;
    }

    company.setCompanyCode(companyCode);
    companyMap.putIfAbsent(companyCode, company);
}

return new ArrayList<>(companyMap.values());
```

---

### 7.3 Stream 只用于简单、无副作用的数据转换

适合 Stream：

```java
List<String> codeList = companyList.stream()
        .map(AiTemplateCompanyDto::getCompanyCode)
        .filter(StringUtils::isNotBlank)
        .map(String::trim)
        .distinct()
        .collect(Collectors.toList());
```

不适合 Stream：

```java
companyList.stream()
        .peek(company -> company.setCompanyCode(company.getCompanyCode().trim()))
        .collect(Collectors.toList());
```

如果涉及修改对象、复杂判断、异常处理、多个业务动作，优先使用普通 `for` 循环。

---

## 8. Optional 使用规范

### 8.1 不要滥用 Optional

不推荐：

```java
Optional.ofNullable(request)
        .map(Request::getUser)
        .map(User::getName)
        .orElse(null);
```

如果普通判空更清楚，就用普通判空。

---

### 8.2 Optional 不用于字段和方法参数

不推荐：

```java
private Optional<String> name;

public void update(Optional<String> name) {
}
```

Optional 只建议用于方法返回值，并且必须能提升可读性。

---

## 9. DTO / VO / Entity 使用规范

### 9.1 不要混用对象职责

推荐分层：

```text
Request DTO ：接收前端参数
Response DTO：返回前端数据
Entity      ：数据库表映射
BO/Domain   ：业务内部流转对象
```

不推荐：

```text
Controller 直接返回 Entity
Service 到处传 Map<String, Object>
```

---

### 9.2 不要滥用 Map<String, Object>

不推荐：

```java
Map<String, Object> result = new HashMap<>();
result.put("name", name);
result.put("code", code);
return result;
```

推荐：

```java
UserResponse response = new UserResponse();
response.setName(name);
response.setCode(code);
return response;
```

除非是非常临时、非常简单的内部结构，否则应定义明确 DTO。

---

## 10. Service 层规范

### 10.1 Service 负责业务编排

Service 可以做：

* 参数校验
* 权限判断
* 外部接口调用
* 数据清洗
* 业务规则判断
* 事务控制
* 调用 Mapper / Feign / 其他 Service

Service 不应该做：

* Controller 参数解析细节
* SQL 拼接
* 大量重复工具逻辑
* 过度复杂的算法细节

---

### 10.2 推荐 Service 方法结构

```java
@Override
public Response handle(Request request) {
    validateRequest(request);

    BusinessContext context = buildContext(request);

    checkPermission(context);

    processBusiness(context);

    return buildResponse(context);
}
```

---

### 10.3 私有方法命名

推荐：

```java
validateRequest()
buildQueryRequest()
queryExternalData()
validateExternalResponse()
normalizeData()
checkPermission()
buildResponse()
```

不推荐：

```java
doHandle()
process()
deal()
handleData()
getData()
```

---

## 11. Controller 层规范

### 11.1 Controller 尽量薄

Controller 只做：

* 接收参数
* 调用 Service
* 返回结果

不推荐在 Controller 写复杂业务逻辑。

推荐：

```java
@PostMapping("/query")
public Result<List<CompanyDto>> query(@RequestBody CompanyQueryRequest request) {
    return Result.success(companyService.query(request));
}
```

---

## 12. 事务规范

### 12.1 事务放在 Service 层

推荐：

```java
@Transactional(rollbackFor = Exception.class)
public void saveTemplate(SaveTemplateRequest request) {
    validateRequest(request);
    saveMainData(request);
    saveRelationData(request);
}
```

---

### 12.2 事务范围不要过大

事务中尽量不要做：

* 慢外部接口调用
* 大文件处理
* 长时间循环
* 不必要的远程调用

---

## 13. 数据库操作规范

### 13.1 更新必须带条件

不允许无条件更新：

```sql
update table set deleted = 1;
```

必须有明确条件：

```sql
update table set deleted = 1 where id = ? and deleted = 0;
```

---

### 13.2 逻辑删除数据要默认过滤

查询时默认加：

```sql
deleted = 0
```

---

### 13.3 唯一性由数据库兜底

业务层可以先查重，但关键唯一性必须由数据库唯一索引保证。

---

## 14. 幂等规范

对于新增、提交、回调、任务执行类接口，需要考虑幂等。

常见方式：

* 唯一业务单号
* 唯一索引
* 状态机控制
* 请求流水号
* 分布式锁
* 乐观锁版本号

不推荐只靠前端防重复点击。

---

## 15. 状态字段规范

状态字段不要直接使用散落字符串。

不推荐：

```java
if ("SUCCESS".equals(status)) {
}
```

推荐：

```java
if (TaskStatusEnum.SUCCESS.name().equals(status)) {
}
```

状态流转要明确：

```text
INIT -> PROCESSING -> SUCCESS
INIT -> PROCESSING -> FAILED
FAILED -> PROCESSING -> SUCCESS
```

---

## 16. 注释规范

### 16.1 注释解释为什么，不解释是什么

不推荐：

```java
// 设置员工编码
request.setCode(staffCode);
```

推荐：

```java
// 外部系统要求 code 字段传员工编码
request.setCode(staffCode);
```

---

### 16.2 复杂业务规则必须写注释

如果某段逻辑来自业务规则、历史兼容、外部系统限制，必须补充注释。

---

## 17. 工具类规范

### 17.1 工具方法必须无状态

工具类不应该依赖 Spring Bean。

推荐：

```java
public final class StaffCodeUtils {

    private StaffCodeUtils() {
    }

    public static String normalize(String staffCode) {
        return StringUtils.trimToNull(staffCode);
    }
}
```

---

### 17.2 不要创建万能工具类

不推荐：

```java
CommonUtils
DateUtils
StringHelper
BusinessUtils
```

推荐按业务或职责拆分：

```java
StaffCodeUtils
TemplateCodeUtils
ExternalResponseUtils
```

---

## 18. AI / Codex 修改代码时必须遵守

### 18.1 修改前先理解上下文

修改代码前必须先查看：

* 当前类
* 接口定义
* DTO 字段
* Feign 方法定义
* 相关异常类
* 相关枚举
* 现有同类代码风格

不要只根据单个片段盲改。

---

### 18.2 保持最小改动

Codex 修改代码时应遵守：

* 不随意重构无关代码
* 不随意改公共接口
* 不随意改数据库字段
* 不随意改异常类型
* 不随意引入新依赖
* 不随意改变原有业务语义

---

### 18.3 改完必须自查

修改完成后必须检查：

* 是否编译通过
* 是否有空指针风险
* 是否改变原业务行为
* 是否缺少日志
* 是否异常信息对用户友好
* 是否引入重复代码
* 是否可以进一步拆小方法
* 是否需要补充单元测试

---

## 19. 推荐代码模板

### 19.1 外部接口查询模板

```java
@Override
public List<ResponseDto> query(String authorization, String businessCode) {
    validateQueryParam(authorization, businessCode);

    String normalizedBusinessCode = businessCode.trim();

    ExternalApiResponse<List<ResponseDto>> response =
            callExternalApi(authorization, normalizedBusinessCode);

    validateExternalResponse(response, normalizedBusinessCode);

    return normalizeAndDistinct(response.getData());
}

private void validateQueryParam(String authorization, String businessCode) {
    if (StringUtils.isBlank(authorization)) {
        throw new WotuValidateException("Authorization不能为空");
    }
    if (StringUtils.isBlank(businessCode)) {
        throw new WotuValidateException("业务编码不能为空");
    }
}

private ExternalApiResponse<List<ResponseDto>> callExternalApi(
        String authorization,
        String businessCode
) {
    QueryRequest request = new QueryRequest();
    request.setCode(businessCode);

    try {
        return externalFeignClient.query(authorization, request);
    } catch (Exception e) {
        log.error("调用外部接口失败, businessCode={}", businessCode, e);
        throw new WotuValidateException("调用外部接口失败，请稍后重试");
    }
}

private void validateExternalResponse(
        ExternalApiResponse<List<ResponseDto>> response,
        String businessCode
) {
    if (response != null && Integer.valueOf(SUCCESS_CODE).equals(response.getCode())) {
        return;
    }

    Integer externalCode = response == null ? null : response.getCode();
    String errorMessage = response == null ? null : response.getErrorMessage();

    log.warn("外部接口返回失败, businessCode={}, externalCode={}, message={}",
            businessCode, externalCode, errorMessage);

    throw new WotuValidateException(
            StringUtils.defaultIfBlank(errorMessage, "查询失败")
    );
}

private List<ResponseDto> normalizeAndDistinct(List<ResponseDto> dataList) {
    if (dataList == null) {
        return new ArrayList<>();
    }

    Map<String, ResponseDto> dataMap = new LinkedHashMap<>();

    for (ResponseDto data : dataList) {
        if (data == null) {
            continue;
        }

        String code = StringUtils.trimToNull(data.getCode());
        if (code == null) {
            continue;
        }

        data.setCode(code);
        dataMap.putIfAbsent(code, data);
    }

    return new ArrayList<>(dataMap.values());
}
```

---

## 20. Codex 输出要求

Codex 每次完成任务后，必须输出：

```text
1. 本次修改了哪些文件
2. 核心改动点
3. 是否改变原有业务行为
4. 是否运行了测试 / 编译
5. 是否存在风险点
```

如果没有运行测试或编译，必须明确说明原因。

---

## 21. 禁止事项

禁止：

* 为了优雅而过度设计
* 为了减少行数牺牲可读性
* 在 Stream 中写复杂副作用
* catch 异常后不处理
* 返回 null 集合
* 使用无意义变量名
* 直接暴露底层异常
* 随意改接口入参出参
* 随意引入新依赖
* 未确认上下文就大范围重构
* 修改无关代码
* 删除看似无用但可能有兼容意义的逻辑

---

## 22. 最终原则

如果不确定怎么写，优先选择：

```text
小方法
清晰命名
提前返回
明确异常
关键日志
少嵌套
少副作用
少魔法值
最小改动
行为不变
```

代码要让半年后的自己能一眼看懂。
