# Turnstile 接入方案（待 ROM 下载站落地时使用）

> Site Key: `0x4AAAAAAGeGPD02o6QPw-OY`
> 状态：**Widget 已创建，等项目**
> 用途：以后做 **ROM 下载站** 时保护下载链接

---

## 一、当前状态

| 项 | 状态 |
|---|---|
| Widget | ✅ 已创建 |
| **Site Key** | `0x4AAAAAAGeGPD02o6QPw-OY`（公开，可嵌前端）|
| **Secret Key** | ❌ **没拿到**，需要在 Cloudflare Dashboard 复制 |
| 接入项目 | ❌ **还没有**（等 ROM 下载站）|

---

## 二、Secret Key 在哪拿

1. 打开 https://dash.cloudflare.com/
2. 左侧 **Turnstile**
3. 找到你创建的那个 widget
4. 点进去 → **Secret Key** → 复制

**Secret 只能放服务端环境变量，绝不能出现在前端代码里。**

```bash
# 服务端环境变量
TURNSTILE_SECRET=<粘贴 secret>
TURNSTILE_HOSTNAMES=你的下载站域名
```

---

## 三、前端嵌入（纯 HTML / 任意框架通用）

```html
<!-- 1. 引入脚本（defer 不阻塞渲染）-->
<script src="https://challenges.cloudflare.com/turnstile/v0/api.js" async defer></script>

<!-- 2. 放 widget（下载按钮附近）-->
<div class="cf-turnstile"
     data-sitekey="0x4AAAAAAGeGPD02o6QPw-OY"
     data-callback="onTurnstileSuccess"
     data-theme="dark"
     data-action="download"></div>
```

**关键属性**：
| 属性 | 值 | 说明 |
|---|---|---|
| `data-sitekey` | `0x4AAAAAAGeGPD02o6QPw-OY` | 你的 sitekey |
| `data-theme` | **`dark`** | HDD 是深色主题，用 dark |
| `data-action` | **`download`** | 服务端校验时要比对这个值 |
| `data-callback` | 函数名 | 验证成功后回调 |

**深色主题配色**（和 HDD 的 `#000000` / `#008BFF` 搭）：
```html
<div class="cf-turnstile"
     data-sitekey="0x4AAAAAAGeGPD02o6QPw-OY"
     data-theme="dark"
     data-appearance="always"
     data-action="download"></div>
```

---

## 四、服务端校验（必须做，否则等于没保护）

### Node / Bun / Deno / CF Workers 通用

```js
async function verifyTurnstile(token, clientIp) {
  const expectedAction = "download";              // 必须和前端的 data-action 一致
  const expectedHostnames = new Set(
    (process.env.TURNSTILE_HOSTNAMES ?? "")
      .split(",").map(h => h.trim()).filter(Boolean)
  );

  // 前置校验：token 格式 + 白名单非空
  if (typeof token !== "string" || token.length === 0 || token.length > 2048
      || expectedHostnames.size === 0) {
    return { ok: false, reason: "bad_input" };
  }

  let result;
  try {
    const r = await fetch("https://challenges.cloudflare.com/turnstile/v0/siteverify", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      signal: AbortSignal.timeout(10_000),        // ★ 10 秒超时
      body: new URLSearchParams({
        secret: process.env.TURNSTILE_SECRET,
        response: token,
        remoteip: clientIp,
      }),
    });
    if (!r.ok) throw new Error(`siteverify ${r.status}`);
    result = await r.json();
  } catch (e) {
    return { ok: false, reason: "verify_error" };
  }

  // ★ 三个条件全要满足
  if (result.success !== true)        return { ok: false, reason: "failed" };
  if (result.action !== expectedAction) return { ok: false, reason: "action_mismatch" };
  if (!expectedHostnames.has(result.hostname)) return { ok: false, reason: "hostname" };

  return { ok: true };
}
```

### 下载路由接入

```js
app.post("/api/download", async (req, res) => {
  const token = req.body["cf-turnstile-response"];
  const clientIp = req.headers["x-forwarded-for"]?.split(",")[0]?.trim() || req.ip;

  const v = await verifyTurnstile(token, clientIp);
  if (!v.ok) return res.status(403).send("forbidden");

  // 验证通过 → 发下载链接（一定要用签名 URL / 短时效 token，别直接给固定路径）
  const url = await makeSignedDownloadUrl(req.body.fileId);
  res.json({ url });
});
```

---

## 五、三个必须注意的坑

### 坑 1：只在前端放 widget 没用

前端 widget 只能证明「浏览器不是纯脚本」，**绕过办法一堆**（直接 POST 不带 token）。
**服务端 siteverify 才是真防护。**

### 坑 2：三个字段都要校验

| 字段 | 不校验的后果 |
|---|---|
| `result.success` | 完全没保护 |
| `result.action` | 攻击者可以拿你**登录页**的 token 来刷**下载** |
| `result.hostname` | 攻击者在自己域名上嵌你的 sitekey，骗你的用户 |

**三个全要查。**

### 坑 3：下载链接别给固定的

即使过了 Turnstile，也不能返回 `/roms/hdd-v1.zip` 这种固定路径——
**被人复制出去就失效了**。

正确做法：**短时效签名 URL**
```
/api/download?token=<HMAC签名>&expires=<时间戳>
```
或者用对象存储的预签名 URL（R2 / S3 都支持）。

---

## 六、以后建站时的接入清单

- [ ] 拿到 Secret Key（Dashboard 复制）
- [ ] 配置 `TURNSTILE_SECRET` 和 `TURNSTILE_HOSTNAMES` 环境变量
- [ ] 前端引入 `api.js` + 放 widget（`data-theme="dark"`，`data-action="download"`）
- [ ] 服务端加 `verifyTurnstile()`
- [ ] 三个字段全校验（success / action / hostname）
- [ ] 下载链接改成短时效签名 URL
- [ ] 测试：不带 token 请求应返回 403

---

## 七、免费额度

| 项 | 额度 |
|---|---|
| 验证次数 | **100 万次/月免费** |
| Widget 数量 | 无限制 |

**对个人 ROM 站完全够用。**

---

*创建：2026-12-03*
*Site Key: 0x4AAAAAAGeGPD02o6QPw-OY*
*状态：等项目*
