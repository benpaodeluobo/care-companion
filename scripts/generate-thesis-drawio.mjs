#!/usr/bin/env node
import fs from 'fs'
import path from 'path'
import { fileURLToPath } from 'url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const outPath = path.join(__dirname, '..', 'docs', 'care-companion-thesis.drawio')

function e(s) {
  return String(s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

function vtext(s) {
  return [...s].join('<br/>')
}

function pageWrap(name, diagramId, innerCells, pageW = 1169, pageH = 827) {
  return `  <diagram id="${diagramId}" name="${e(name)}">
    <mxGraphModel dx="1200" dy="800" grid="1" gridSize="10" guides="1" tooltips="1" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="${pageW}" pageHeight="${pageH}" math="0" shadow="0">
      <root>
        <mxCell id="0"/>
        <mxCell id="1" parent="0"/>
${innerCells}
      </root>
    </mxGraphModel>
  </diagram>`
}

function rect(id, x, y, w, h, text, style) {
  return `        <mxCell id="${id}" value="${e(text)}" style="${style}" vertex="1" parent="1">
          <mxGeometry x="${x}" y="${y}" width="${w}" height="${h}" as="geometry"/>
        </mxCell>`
}

function vrect(id, x, y, w, h, chars) {
  return `        <mxCell id="${id}" value="${e(vtext(chars))}" style="rounded=1;whiteSpace=wrap;html=1;fillColor=#d5e8d4;strokeColor=#82b366;align=center;verticalAlign=middle;fontSize=11;" vertex="1" parent="1">
          <mxGeometry x="${x}" y="${y}" width="${w}" height="${h}" as="geometry"/>
        </mxCell>`
}

function edge(id, src, tgt, text = '', ex = '') {
  const lab = text ? ` label="${e(text)}"` : ''
  return `        <mxCell id="${id}" style="endArrow=classic;html=1;${ex}" edge="1" parent="1" source="${src}" target="${tgt}"${lab}>
          <mxGeometry relative="1" as="geometry"/>
        </mxCell>`
}

/** 水平虚线分隔层 */
function dashedSep(id, y, x1, x2) {
  return `        <mxCell id="${id}" value="" style="endArrow=none;dashed=1;html=1;strokeWidth=1;strokeColor=#999999;" edge="1" parent="1">
          <mxGeometry width="50" height="50" relative="1" as="geometry">
            <mxPoint x="${x1}" y="${y}" as="sourcePoint"/>
            <mxPoint x="${x2}" y="${y}" as="targetPoint"/>
          </mxGeometry>
        </mxCell>`
}

/** 模块底部 → 总线 Y → 竖条顶：正交折线 */
function edgeBusToStrip(eid, modId, stripId, modCx, modBottomY, busY, stripCx, stripTopY) {
  return `        <mxCell id="${eid}" style="endArrow=classic;html=1;orthogonalEdgeStyle=1;rounded=0;jumpStyle=arc;" edge="1" parent="1" source="${modId}" target="${stripId}">
          <mxGeometry relative="1" as="geometry">
            <Array as="points">
              <mxPoint x="${modCx}" y="${busY}"/>
              <mxPoint x="${stripCx}" y="${busY}"/>
            </Array>
          </mxGeometry>
        </mxCell>`
}

let gid = 2

function nid() {
  return String(gid++)
}

// ----- Page 1：分层架构（左侧层名 + 各层多模块拆分 + 虚线分隔）-----
gid = 10
const LX = 22
const LW = 38
const CX = 78
const GAP = 10
const BW = 338
const CW = 3 * BW + 2 * GAP
const p1 = []

function layerLabel(id, y, h, name) {
  p1.push(vrect(id, LX, y, LW, h, name))
}

function box(id, x, y, w, h, text, fill, stroke) {
  p1.push(
    rect(
      id,
      x,
      y,
      w,
      h,
      text,
      `rounded=1;whiteSpace=wrap;html=1;fillColor=${fill};strokeColor=${stroke};fontStyle=0;fontSize=11;align=center;`
    )
  )
}

// —— 用户层：三端并列 ——
const L1 = String(gid++)
layerLabel(L1, 42, 54, '用户层')
const u1 = String(gid++)
const u2 = String(gid++)
const u3 = String(gid++)
box(u1, CX, 36, BW, 52, 'C端用户小程序\n预约·支付·券·评价', '#d5e8d4', '#82b366')
box(u2, CX + BW + GAP, 36, BW, 52, '陪诊师小程序\n抢单·履约·收益', '#d5e8d4', '#82b366')
box(u3, CX + 2 * (BW + GAP), 36, BW, 52, 'PC 管理后台\nVue3 + Element Plus', '#d5e8d4', '#82b366')
p1.push(dashedSep(String(gid++), 96, LX, CX + CW + 8))

// —— 接入层：拆分 ——
const L2 = String(gid++)
layerLabel(L2, 108, 50, '接入层')
const a1 = String(gid++)
const a2 = String(gid++)
const a3 = String(gid++)
box(a1, CX, 104, BW, 46, 'HTTPS / TLS\n传输加密', '#ffe6cc', '#d79b00')
box(a2, CX + BW + GAP, 104, BW, 46, 'REST 控制器\nclient / provider / admin', '#ffe6cc', '#d79b00')
box(a3, CX + 2 * (BW + GAP), 104, BW, 46, 'Spring Security\nJWT · 过滤器 · CORS', '#ffe6cc', '#d79b00')
p1.push(dashedSep(String(gid++), 158, LX, CX + CW + 8))

// —— 应用层：业务分域 + 横切 ——
const L3 = String(gid++)
layerLabel(L3, 200, 138, '应用层')
const bizW = 250
const bizGap = 8
const bizRowW = 3 * bizW + 2 * bizGap
const bizX0 = CX
const cutW = CW - bizRowW - GAP
const cutX = CX + bizRowW + GAP

const b11 = String(gid++)
const b12 = String(gid++)
const b13 = String(gid++)
const b21 = String(gid++)
const b22 = String(gid++)
const b23 = String(gid++)
const appCut = String(gid++)

box(b11, bizX0, 176, bizW, 50, '用户·陪诊师域\n注册认证·资料', '#fff2cc', '#d6b656')
box(b12, bizX0 + bizW + bizGap, 176, bizW, 50, '订单·派单域\n抢单池·调度·状态机', '#fff2cc', '#d6b656')
box(b13, bizX0 + 2 * (bizW + bizGap), 176, bizW, 50, '支付·退款域\n券核销·对账', '#fff2cc', '#d6b656')

box(b21, bizX0, 234, bizW, 48, '服务·评价域\n类型·加购·评价', '#fff2cc', '#d6b656')
box(b22, bizX0 + bizW + bizGap, 234, bizW, 48, '运营·配置域\n公告·FAQ·参数', '#fff2cc', '#d6b656')
box(b23, bizX0 + 2 * (bizW + bizGap), 234, bizW, 48, '消息·统计域\n模板·看板·XXL', '#fff2cc', '#d6b656')

box(
  appCut,
  cutX,
  176,
  cutW,
  106,
  '横切\nRBAC 权限\n操作日志 AOP\n全局异常 R\n声明式事务',
  '#e1d5e7',
  '#9673a6'
)
p1.push(dashedSep(String(gid++), 292, LX, CX + CW + 8))

// —— 中间件层：六项 ——
const L4 = String(gid++)
layerLabel(L4, 312, 52, '中间件')
const mwW = Math.floor((CW - 5 * GAP) / 6)
let mx = CX
const m1 = String(gid++)
const m2 = String(gid++)
const m3 = String(gid++)
const m4 = String(gid++)
const m5 = String(gid++)
const m6 = String(gid++)
box(m1, mx, 304, mwW, 48, 'Redis\n首页缓存', '#f8cecc', '#b85450')
mx += mwW + GAP
box(m2, mx, 304, mwW, 48, 'Redis\n抢券 Lua', '#f8cecc', '#b85450')
mx += mwW + GAP
box(m3, mx, 304, mwW, 48, 'Redis\n抢单池', '#f8cecc', '#b85450')
mx += mwW + GAP
box(m4, mx, 304, mwW, 48, 'Redisson\n锁·幂等', '#f8cecc', '#b85450')
mx += mwW + GAP
box(m5, mx, 304, mwW, 48, 'RabbitMQ\n异步事件', '#dae8fc', '#6c8ebf')
mx += mwW + GAP
box(m6, mx, 304, mwW, 48, '第三方\n支付宝·邮件·文件', '#dae8fc', '#6c8ebf')
p1.push(dashedSep(String(gid++), 364, LX, CX + CW + 8))

// —— 数据层：三库逻辑划分 ——
const L5 = String(gid++)
layerLabel(L5, 384, 54, '数据层')
const dw = Math.floor((CW - 2 * GAP) / 3)
const d1 = String(gid++)
const d2 = String(gid++)
const d3 = String(gid++)
box(
  d1,
  CX,
  376,
  dw,
  54,
  'MySQL\n业务核心表\n用户·订单·券',
  '#e1d5e7',
  '#9673a6'
)
box(
  d2,
  CX + dw + GAP,
  376,
  dw,
  54,
  'MySQL\n权限与配置\nRBAC·system_config',
  '#e1d5e7',
  '#9673a6'
)
box(
  d3,
  CX + 2 * (dw + GAP),
  376,
  dw,
  54,
  'MySQL\n流水与内容\n支付·日志·文案',
  '#e1d5e7',
  '#9673a6'
)
p1.push(dashedSep(String(gid++), 438, LX, CX + CW + 8))

// —— 基础设施层：五项 ——
const L6 = String(gid++)
layerLabel(L6, 454, 48, '基础设施')
const iw = Math.floor((CW - 4 * GAP) / 5)
let ix = CX
const i1 = String(gid++)
const i2 = String(gid++)
const i3 = String(gid++)
const i4 = String(gid++)
const i5 = String(gid++)
box(i1, ix, 448, iw, 46, '云服务器\n计算', '#dae8fc', '#6c8ebf')
ix += iw + GAP
box(i2, ix, 448, iw, 46, '容器\nDocker', '#dae8fc', '#6c8ebf')
ix += iw + GAP
box(i3, ix, 448, iw, 46, '反向代理\nNginx', '#dae8fc', '#6c8ebf')
ix += iw + GAP
box(i4, ix, 448, iw, 46, '网络与\n负载均衡', '#dae8fc', '#6c8ebf')
ix += iw + GAP
box(i5, ix, 448, iw, 46, '备份与\n监控', '#dae8fc', '#6c8ebf')

// 层间主链路（取中间列，避免箭头过密；同层模块为并列关系）
p1.push(edge(String(gid++), u2, a2, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
p1.push(edge(String(gid++), a2, b12, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
p1.push(edge(String(gid++), appCut, m3, '', 'exitX=0.5;exitY=1;entryX=0.75;entryY=0;'))
p1.push(edge(String(gid++), b12, m3, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
p1.push(edge(String(gid++), m3, d2, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
p1.push(edge(String(gid++), d2, i3, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))

// 补充：左列用户接入、右列管理接入
p1.push(edge(String(gid++), u1, a1, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
p1.push(edge(String(gid++), u3, a3, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
p1.push(edge(String(gid++), a1, b11, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
p1.push(edge(String(gid++), a3, b22, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))

const page1 = pageWrap('01-系统架构图', 'p-arch', p1.join('\n'), 1240, 980)

// ----- Page 2：系统功能结构（总线 + 正交分叉 + 末级竖条，功能覆盖三端）-----
gid = 200
const p2 = []

const r = String(gid++)
const p = String(gid++)
p2.push(
  rect(r, 520, 24, 360, 42, '陪诊帮陪诊服务平台', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#f5f5f5;fontStyle=1;fontSize=15;')
)
p2.push(
  rect(p, 580, 82, 260, 36, '系统门户（统一入口）', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#e1d5e7;strokeColor=#9673a6;fontStyle=1;')
)
p2.push(edge(String(gid++), r, p, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))

const busMain = String(gid++)
p2.push(
  `        <mxCell id="${busMain}" value="" style="endArrow=none;html=1;strokeWidth=2;strokeColor=#666666;" edge="1" parent="1">
          <mxGeometry width="50" height="50" relative="1" as="geometry">
            <mxPoint x="40" y="148" as="sourcePoint"/>
            <mxPoint x="1460" y="148" as="targetPoint"/>
          </mxGeometry>
        </mxCell>`
)
p2.push(edge(String(gid++), p, busMain, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))

const ma = String(gid++)
const mu = String(gid++)
const mp = String(gid++)
p2.push(
  rect(ma, 40, 118, 560, 34, '平台管理子系统（PC Web）', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#fff2cc;strokeColor=#d6b656;fontStyle=1;')
)
p2.push(
  rect(mu, 640, 118, 420, 34, '用户端子系统（微信小程序）', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#fff2cc;strokeColor=#d6b656;fontStyle=1;')
)
p2.push(
  rect(mp, 1080, 118, 400, 34, '陪诊师端子系统（微信小程序）', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#fff2cc;strokeColor=#d6b656;fontStyle=1;')
)

p2.push(edge(String(gid++), p, ma, '', 'exitX=0.15;exitY=1;entryX=0.5;entryY=0;orthogonalEdgeStyle=1;'))
p2.push(edge(String(gid++), p, mu, '', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;orthogonalEdgeStyle=1;'))
p2.push(edge(String(gid++), p, mp, '', 'exitX=0.85;exitY=1;entryX=0.5;entryY=0;orthogonalEdgeStyle=1;'))

const busPlat = String(gid++)
p2.push(
  `        <mxCell id="${busPlat}" value="" style="endArrow=none;html=1;strokeWidth=1;strokeColor=#999999;dashed=1;" edge="1" parent="1">
          <mxGeometry width="50" height="50" relative="1" as="geometry">
            <mxPoint x="50" y="188" as="sourcePoint"/>
            <mxPoint x="590" y="188" as="targetPoint"/>
          </mxGeometry>
        </mxCell>`
)

const stripW = 36
const stripH = 228
const gap = 8
const busY = 188
const stripTop = 208

function placeStripsFor(modId, modX, modW, modY, modH, labels) {
  const modCx = modX + modW / 2
  const modBottom = modY + modH
  const n = labels.length
  const totalW = n * stripW + (n - 1) * gap
  let startX = modX + (modW - totalW) / 2
  for (let i = 0; i < n; i++) {
    const sid = String(gid++)
    p2.push(vrect(sid, startX, stripTop, stripW, stripH, labels[i]))
    const stripCx = startX + stripW / 2
    p2.push(edgeBusToStrip(String(gid++), modId, sid, modCx, modBottom, busY, stripCx, stripTop))
    startX += stripW + gap
  }
}

placeStripsFor(ma, 40, 560, 118, 34, [
  '用户管理',
  '陪诊师管理',
  '服务类型',
  '订单管理',
  '评价管理',
  '优惠券',
  '财务统计',
  '退款审核',
  '系统配置',
  '数据看板',
  '消息与日志',
  '权限管理',
])

placeStripsFor(mu, 640, 420, 118, 34, [
  '注册登录',
  '首页服务',
  '预约下单',
  '支付订单',
  '抢券中心',
  '订单管理',
  '退款申请',
  '服务评价',
  '个人中心',
  '帮助中心',
])

placeStripsFor(mp, 1080, 400, 118, 34, [
  '注册认证',
  '抢单接单',
  '服务执行',
  '上传凭证',
  '订单列表',
  '收益明细',
  '提现申请',
  '评价查看',
  '设置中心',
])

const page2 = pageWrap('02-系统功能结构图', 'p-func', p2.join('\n'), 1520, 980)

// ----- Page 3 -----
gid = 300
const b0 = String(gid++)
const b1 = String(gid++)
const b2 = String(gid++)
const b3 = String(gid++)
const d0 = String(gid++)
const b4 = String(gid++)
const b5 = String(gid++)
const b6 = String(gid++)
const b7 = String(gid++)
const bx = String(gid++)
const bz = String(gid++)

const p3 = [
  rect(b0, 500, 30, 100, 40, '开始', 'ellipse;whiteSpace=wrap;html=1;fillColor=#d5e8d4;'),
  rect(b1, 460, 90, 180, 40, '选择服务并填写预约', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;'),
  rect(b2, 460, 150, 180, 40, '提交订单（分布式锁）', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;'),
  rect(b3, 460, 210, 180, 40, '发起支付', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;'),
  `        <mxCell id="${d0}" value="支付成功？" style="rhombus;whiteSpace=wrap;html=1;fillColor=#fff2cc;" vertex="1" parent="1">
          <mxGeometry x="480" y="270" width="140" height="80" as="geometry"/>
        </mxCell>`,
  rect(b4, 460, 380, 180, 40, '核销优惠券·待派单', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;'),
  rect(b5, 460, 440, 180, 40, '入抢单池·抢单·服务履约', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;'),
  rect(b6, 460, 500, 180, 40, '用户评价', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;'),
  rect(b7, 500, 560, 100, 40, '结束', 'ellipse;whiteSpace=wrap;html=1;fillColor=#f8cecc;'),
  rect(bx, 720, 288, 150, 44, '待支付或失败', 'rounded=1;whiteSpace=wrap;html=1;fillColor=#e6e6e6;'),
  rect(bz, 740, 370, 100, 40, '结束', 'ellipse;whiteSpace=wrap;html=1;fillColor=#f8cecc;'),
  edge(String(gid++), b0, b1),
  edge(String(gid++), b1, b2),
  edge(String(gid++), b2, b3),
  edge(String(gid++), b3, d0),
  edge(String(gid++), d0, b4, '是'),
  edge(String(gid++), b4, b5),
  edge(String(gid++), b5, b6),
  edge(String(gid++), b6, b7),
  edge(String(gid++), d0, bx, '否', 'exitX=1;exitY=0.5;entryX=0;entryY=0.5;'),
  edge(String(gid++), bx, bz),
]

const page3 = pageWrap('03-订单支付与履约流程', 'p-flow', p3.join('\n'))

// ----- Page 4 ER：上部 Chen（参考系统管理 RBAC 经典画法）；下部业务核心 Crow’s Foot -----
gid = 400
const ER_LABEL = {
  biz_user: 'C端用户（biz_user）',
  biz_provider: '陪诊师（biz_provider）',
  service_type: '服务类型（service_type）',
  coupon: '优惠券模板（coupon）',
  biz_order: '订单（biz_order）',
  user_coupon: '用户持有券（user_coupon）',
  payment_record: '支付流水（payment_record）',
  refund_record: '退款记录（refund_record）',
  biz_review: '评价（biz_review）',
}

function chenDia(id, x, y, w, h, text) {
  return `        <mxCell id="${id}" value="${e(text)}" style="rhombus;whiteSpace=wrap;html=1;fillColor=#fff2cc;strokeColor=#d6b656;align=center;verticalAlign=middle;fontSize=12;" vertex="1" parent="1">
          <mxGeometry x="${x}" y="${y}" width="${w}" height="${h}" as="geometry"/>
        </mxCell>`
}

function chenEnt(id, x, y, w, h, text) {
  return rect(
    id,
    x,
    y,
    w,
    h,
    text,
    'rounded=0;whiteSpace=wrap;html=1;fillColor=#ffffff;strokeColor=#000000;fontStyle=1;fontSize=11;align=center;'
  )
}

const er = []
er.push(
  rect(
    String(gid++),
    48,
    12,
    520,
    26,
    '系统管理与访问控制（Chen 表示法：矩形=实体，菱形=联系）',
    'rounded=0;whiteSpace=wrap;html=1;fillColor=#f5f5f5;strokeColor=#666666;fontStyle=1;fontSize=11;align=left;spacingLeft=6;'
  )
)

const eMsg = String(gid++)
const eLog = String(gid++)
const eAdm = String(gid++)
const eRole = String(gid++)
const ePerm = String(gid++)
const rRecv = String(gid++)
const rGen = String(gid++)
const rOwn = String(gid++)
const rCfg = String(gid++)

er.push(chenEnt(eMsg, 400, 44, 188, 46, '消息（message_send_log）'))
er.push(chenEnt(eLog, 52, 228, 188, 46, '操作日志（operation_log）'))
er.push(chenEnt(eAdm, 400, 208, 188, 50, '管理员（sys_admin）'))
er.push(chenEnt(eRole, 400, 392, 188, 46, '角色（sys_role）'))
er.push(chenEnt(ePerm, 400, 556, 188, 46, '权限（sys_permission）'))

er.push(chenDia(rRecv, 438, 118, 112, 64, '接收'))
er.push(chenDia(rGen, 258, 228, 104, 56, '产生'))
er.push(chenDia(rOwn, 438, 292, 112, 64, '拥有'))
er.push(chenDia(rCfg, 438, 468, 112, 64, '配置'))

er.push(edge(String(gid++), eAdm, rRecv, '', 'exitX=0.5;exitY=0;entryX=0.5;entryY=1;'))
er.push(edge(String(gid++), rRecv, eMsg, '', 'exitX=0.5;exitY=0;entryX=0.5;entryY=1;'))
er.push(edge(String(gid++), eAdm, rGen, '1', 'exitX=0;exitY=0.5;entryX=1;entryY=0.5;'))
er.push(edge(String(gid++), rGen, eLog, 'N', 'exitX=0;exitY=0.5;entryX=1;entryY=0.5;'))
er.push(edge(String(gid++), eAdm, rOwn, '1', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
er.push(edge(String(gid++), rOwn, eRole, 'N', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
er.push(edge(String(gid++), eRole, rCfg, '1', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))
er.push(edge(String(gid++), rCfg, ePerm, 'N', 'exitX=0.5;exitY=1;entryX=0.5;entryY=0;'))

er.push(
  rect(
    String(gid++),
    48,
    632,
    720,
    22,
    '业务域核心实体（简化 IE/Crow’s Foot）；管理员与角色多对多由表 sys_admin_role 落地，角色与权限由 sys_role_permission 落地。',
    'rounded=0;whiteSpace=wrap;html=1;fillColor=#f5f5f5;strokeColor=#666666;fontStyle=0;fontSize=10;align=left;spacingLeft=6;'
  )
)

function ent(tableKey, x, y, w = 148, h = 44) {
  const id = String(gid++)
  return [
    id,
    rect(
      id,
      x,
      y,
      w,
      h,
      ER_LABEL[tableKey] || tableKey,
      'rounded=0;whiteSpace=wrap;html=1;fillColor=#ffffff;strokeColor=#000000;fontStyle=1;fontSize=10;'
    ),
  ]
}

const E = {}
for (const [k, x, y] of [
  ['biz_user', 48, 668],
  ['biz_provider', 212, 668],
  ['service_type', 376, 668],
  ['coupon', 540, 668],
  ['biz_order', 200, 752],
  ['user_coupon', 420, 752],
  ['payment_record', 48, 836],
  ['refund_record', 212, 836],
  ['biz_review', 376, 836],
]) {
  const [id, cell] = ent(k, x, y)
  E[k] = id
  er.push(cell)
}

function erel(a, b, label) {
  return edge(String(gid++), E[a], E[b], label, 'startArrow=ERone;endArrow=ERmany;html=1;')
}

er.push(erel('biz_user', 'biz_order', '1:N'))
er.push(erel('biz_provider', 'biz_order', '0:N'))
er.push(erel('service_type', 'biz_order', '1:N'))
er.push(erel('biz_user', 'user_coupon', '1:N'))
er.push(erel('coupon', 'user_coupon', '1:N'))
er.push(erel('biz_order', 'user_coupon', 'N:1'))
er.push(erel('biz_order', 'payment_record', '1:N'))
er.push(erel('biz_order', 'refund_record', '1:N'))
er.push(erel('biz_order', 'biz_review', '1:1'))

const page4 = pageWrap('04-ER图-核心实体', 'p-er', er.join('\n'), 1169, 980)

// ----- Page 5 Use case（含 UML <<include>> / <<extend>>）-----
gid = 500
const swim = String(gid++)
const lines = []
lines.push(
  `        <mxCell id="${swim}" value="陪诊帮系统" style="swimlane;startSize=22;html=1;fillColor=none;horizontal=1;" vertex="1" parent="1">
          <mxGeometry x="200" y="20" width="920" height="780" as="geometry"/>
        </mxCell>`
)
const ucLeg = String(gid++)
lines.push(
  `        <mxCell id="${ucLeg}" value="UML 关系说明&#xa;&lt;&lt;include&gt;&gt;：基用例执行过程中固定调用子用例，箭头由基用例指向被包含用例。&#xa;&lt;&lt;extend&gt;&gt;：在特定条件下由扩展用例追加行为，箭头由扩展用例指向基用例。" style="rounded=1;whiteSpace=wrap;html=1;fillColor=#fff9e6;strokeColor=#d6b656;align=left;spacingLeft=8;fontSize=10;verticalAlign=top;" vertex="1" parent="${swim}">
          <mxGeometry x="612" y="34" width="288" height="76" as="geometry"/>
        </mxCell>`
)

function actor(id, x, y, name) {
  return `        <mxCell id="${id}" value="${e(name)}" style="shape=umlActor;verticalLabelPosition=bottom;html=1;verticalAlign=top;" vertex="1" parent="1">
          <mxGeometry x="${x}" y="${y}" width="36" height="72" as="geometry"/>
        </mxCell>`
}

function oval(parent, id, x, y, w, h, text) {
  return `        <mxCell id="${id}" value="${e(text)}" style="ellipse;whiteSpace=wrap;html=1;fillColor=#dae8fc;strokeColor=#6c8ebf;" vertex="1" parent="${parent}">
          <mxGeometry x="${x}" y="${y}" width="${w}" height="${h}" as="geometry"/>
        </mxCell>`
}

/** UML：基用例 → 被包含用例，箭头指向被包含方 */
function umlInclude(eid, source, target) {
  return `        <mxCell id="${eid}" value="&lt;&lt;include&gt;&gt;" style="endArrow=open;html=1;dashed=1;endSize=10;fontSize=11;align=center;" edge="1" parent="1" source="${source}" target="${target}">
          <mxGeometry relative="1" as="geometry"/>
        </mxCell>`
}

/** UML：扩展用例 → 基用例，箭头指向基用例 */
function umlExtend(eid, source, target) {
  return `        <mxCell id="${eid}" value="&lt;&lt;extend&gt;&gt;" style="endArrow=open;html=1;dashed=1;endSize=10;fontSize=11;align=center;" edge="1" parent="1" source="${source}" target="${target}">
          <mxGeometry relative="1" as="geometry"/>
        </mxCell>`
}

function ucline(a, c) {
  return `        <mxCell id="${String(gid++)}" style="endArrow=none;html=1;" edge="1" parent="1" source="${a}" target="${c}">
          <mxGeometry relative="1" as="geometry"/>
        </mxCell>`
}

const act1 = String(gid++)
const act2 = String(gid++)
const act3 = String(gid++)
lines.push(actor(act1, 80, 120, 'C端用户'))
lines.push(actor(act2, 80, 300, '陪诊师'))
lines.push(actor(act3, 80, 520, '平台管理员'))

// —— C 端主用例（上区）
const c1 = String(gid++)
const c2 = String(gid++)
const c3 = String(gid++)
const c4 = String(gid++)
const c5 = String(gid++)
const c6 = String(gid++)
lines.push(oval(swim, c1, 30, 36, 100, 46, '注册登录'))
lines.push(oval(swim, c2, 160, 36, 100, 46, '预约下单'))
lines.push(oval(swim, c3, 290, 36, 100, 46, '支付订单'))
lines.push(oval(swim, c4, 420, 36, 100, 46, '抢券'))
lines.push(oval(swim, c5, 550, 36, 100, 46, '申请退款'))
lines.push(oval(swim, c6, 30, 110, 100, 46, '评价服务'))

// C 端：预约下单 <<include>> 子用例
const c2i1 = String(gid++)
const c2i2 = String(gid++)
const c2e1 = String(gid++)
lines.push(oval(swim, c2i1, 520, 120, 118, 44, '选择服务与时间'))
lines.push(oval(swim, c2i2, 660, 120, 118, 44, '预占优惠券'))
lines.push(oval(swim, c2e1, 520, 190, 118, 44, '加购附加项'))
lines.push(umlInclude(String(gid++), c2, c2i1))
lines.push(umlInclude(String(gid++), c2, c2i2))
lines.push(umlExtend(String(gid++), c2e1, c2))

// C 端：支付订单 <<include>>
const c3i1 = String(gid++)
lines.push(oval(swim, c3i1, 290, 120, 118, 44, '写入支付流水'))
lines.push(umlInclude(String(gid++), c3, c3i1))

// —— 陪诊师（中区）
const c7 = String(gid++)
const c8 = String(gid++)
const c9 = String(gid++)
lines.push(oval(swim, c7, 160, 300, 110, 48, '抢单接单'))
lines.push(oval(swim, c8, 310, 300, 110, 48, '履约与凭证'))
lines.push(oval(swim, c9, 460, 300, 110, 48, '收益提现'))

const c7i1 = String(gid++)
const c7i2 = String(gid++)
const c7e1 = String(gid++)
lines.push(oval(swim, c7i1, 160, 390, 120, 44, '校验池与资格'))
lines.push(oval(swim, c7i2, 300, 390, 120, 44, '更新订单归属'))
lines.push(oval(swim, c7e1, 440, 390, 120, 44, '加急抢单模式'))
lines.push(umlInclude(String(gid++), c7, c7i1))
lines.push(umlInclude(String(gid++), c7, c7i2))
lines.push(umlExtend(String(gid++), c7e1, c7))

// —— 管理员（下区，贴近「组织机构/用户/角色」类用例的 include / extend 结构）
const c10 = String(gid++)
const aNewAdm = String(gid++)
const aEditAdm = String(gid++)
const aNewRole = String(gid++)
const aRolePerm = String(gid++)
const c11 = String(gid++)
lines.push(oval(swim, c10, 24, 452, 118, 46, '用户与师管理'))
lines.push(oval(swim, aNewAdm, 158, 452, 108, 46, '新增管理员'))
lines.push(oval(swim, aEditAdm, 278, 452, 108, 46, '编辑管理员'))
lines.push(oval(swim, aNewRole, 398, 452, 108, 46, '新增角色'))
lines.push(oval(swim, aRolePerm, 518, 452, 118, 46, '角色权限配置'))
lines.push(oval(swim, c11, 658, 452, 118, 46, '审核退款'))

const c10i1 = String(gid++)
const c10i2 = String(gid++)
lines.push(oval(swim, c10i1, 24, 548, 118, 42, '查询与筛选'))
lines.push(oval(swim, c10i2, 154, 548, 118, 42, '变更用户/师状态'))
lines.push(umlInclude(String(gid++), c10, c10i1))
lines.push(umlInclude(String(gid++), c10, c10i2))

const aEditI1 = String(gid++)
const aEditI2 = String(gid++)
const aEditE1 = String(gid++)
lines.push(oval(swim, aEditI1, 248, 548, 108, 42, '分配角色'))
lines.push(oval(swim, aEditI2, 368, 548, 108, 42, '修改账号信息'))
lines.push(oval(swim, aEditE1, 488, 548, 118, 42, '配置数据权限'))
lines.push(umlInclude(String(gid++), aEditAdm, aEditI1))
lines.push(umlInclude(String(gid++), aEditAdm, aEditI2))
lines.push(umlExtend(String(gid++), aEditE1, aEditAdm))

const c11i1 = String(gid++)
const c11i2 = String(gid++)
const c11e1 = String(gid++)
lines.push(oval(swim, c11i1, 618, 548, 118, 42, '校验可退状态'))
lines.push(oval(swim, c11i2, 748, 548, 118, 42, '关单并退券'))
lines.push(oval(swim, c11e1, 618, 628, 128, 42, '支付宝原路退款'))
lines.push(umlInclude(String(gid++), c11, c11i1))
lines.push(umlInclude(String(gid++), c11, c11i2))
lines.push(umlExtend(String(gid++), c11e1, c11))

for (const c of [c1, c2, c3, c4, c5, c6]) lines.push(ucline(act1, c))
for (const c of [c7, c8, c9]) lines.push(ucline(act2, c))
for (const c of [c10, aNewAdm, aEditAdm, aNewRole, aRolePerm, c11]) lines.push(ucline(act3, c))

const page5 = pageWrap('05-用例图', 'p-uc', lines.join('\n'), 1240, 900)

const mxfile = `<?xml version="1.0" encoding="UTF-8"?>
<mxfile host="app.diagrams.net" modified="2026-04-02T12:00:00.000Z" agent="care-companion-thesis" version="22.1.0" type="device" pages="5">
${page1}
${page2}
${page3}
${page4}
${page5}
</mxfile>
`

fs.mkdirSync(path.dirname(outPath), { recursive: true })
fs.writeFileSync(outPath, mxfile, 'utf8')
console.log('Wrote', outPath)
