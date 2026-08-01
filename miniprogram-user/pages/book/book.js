const req = require('../../utils/request.js')

/** 分位累加，避免 0.1+0.2 类浮点误差 */
function yuanFromCents(cents) {
    return (Math.round(cents) / 100).toFixed(2)
}

function parseYuan(v) {
    const n = Number(v)
    return Number.isFinite(n) ? n : 0
}

/** 优惠券仅对陪诊服务基础价格生效，加购服务原价叠加 */
function calcPayAmount(t, userCouponId, usable, addonExtraYuan) {
//1、判断服务价格、附加服务价格并将价格转成分
    if (!t) return '0.00'
    const baseCents = Math.round(parseYuan(t.price) * 100)//
    const addonCents = Math.round(parseYuan(addonExtraYuan) * 100)
    if (baseCents + addonCents < 1) return '0.01'
// 2、没有卷就原价结算
    if (!userCouponId || !usable || !usable.length) return yuanFromCents(baseCents + addonCents)
//3、找到用户选择的卷
    const uc = usable.find(
        (x) => Number(x.userCoupon && x.userCoupon.id) === Number(userCouponId)
    )
    //找不到就原价
    if (!uc || Number(uc.displayStatus) !== 0) return yuanFromCents(baseCents + addonCents)
//4、拿到优惠券模板信息
    const c = uc.coupon
    if (!c) return yuanFromCents(baseCents + addonCents)
//5、判断是否满足优惠券最低消费
    const minCents = Math.round(parseYuan(c.minAmount) * 100)
    if (baseCents < minCents) return yuanFromCents(baseCents + addonCents)
//6、计算优惠后价格
    //// 1=满减  2=折扣
    let discountedBase = baseCents
    const dt = Number(c.discountType)
    //a、满减价格
    if (dt === 1) {
        const dvCents = Math.round(parseYuan(c.discountValue) * 100)
        const discountCents = Math.min(dvCents, baseCents - 1)//减免价格
        // 服务价格 - 优惠金额
        discountedBase = baseCents - discountCents
    } else {
        //b.打折价格
        const ratio = parseYuan(c.discountValue)//几折
        // 服务价格 × 折扣
        discountedBase = Math.round(baseCents * ratio)
        if (discountedBase < 1) discountedBase = 1
    }

    return yuanFromCents(discountedBase + addonCents)
}

Page({
    data: {
        types: [],
        rangeNames: [],
        svcIndex: 0,
        sid: 0,
        serviceCity: '',
        serviceAddress: '',
        hospital: '',
        contact: '',
        remark: '',
        date: '',
        time: '09:00',
        payAmount: '0.00',
        couponRange: ['不使用优惠券'],
        couponIndex: 0,
        userCouponId: null,
        usableCoupons: [],// 可用优惠券
        filteredCoupons: [],// 过滤后的优惠券
        addons: [],
        selectedAddonMap: {}
    },
    onLoad(q) {
        const sid = Number(q.sid) || 0// 服务id
        this.setData({sid})
        this.init()
    },
    /**
     * 计算加购服务原价叠加
     * @returns
     */
    addonExtra() {
        let cents = 0//总价
        const m = this.data.selectedAddonMap || {}
        // 遍历所有加购服务，累加加购服务原价
        for (const a of this.data.addons || []) {
            const aid = a && a.id// 加购服务id
            const on = m[aid] || m[String(aid)]
            if (on) cents += Math.round(parseYuan(a.extraPrice) * 100)// 累加加购服务原价
        }
        return cents / 100
    },

    // 计算价格
    syncPay() {
        // 1. 当前选中的服务
        const t = this.data.types[this.data.svcIndex]// 服务
        //2、最终价格
        const payAmount = calcPayAmount(
            t,
            this.data.userCouponId,// 用户选中的优惠券ID
            this.data.usableCoupons,// 可用优惠券
            this.addonExtra()// 加购服务原价叠加
        )
        // 3. 把算好的价格更新到页面上显示
        this.setData({payAmount})
    },
    async loadAddons(typeId) {
        if (!typeId) {
            this.setData({addons: [], selectedAddonMap: {}})
            return
        }
        try {
            const list = await req.get('/client/service-type/' + typeId + '/items')
            this.setData({addons: list || [], selectedAddonMap: {}}, () => this.syncPay())
        } catch (_) {
            this.setData({addons: [], selectedAddonMap: {}}, () => this.syncPay())
        }
    },
    /** 过滤优惠券，根据服务价格和优惠券最小金额 */
    filterCouponsByPrice(usable, price) {
        const now = Date.now()
        return usable.filter((x) => {
            if (Number(x.displayStatus) !== 0) return false
            if (!x.coupon) return false// 优惠券不存在
            if (price < Number(x.coupon.minAmount || 0)) return false// 服务价格低于优惠券最小金额
            if (x.coupon.endTime && new Date(x.coupon.endTime.replace(/-/g, '/')).getTime() <= now) return false// 优惠券已过期
            return true
        })
    },

    async init() {
        const sid = this.data.sid

        if (!sid || sid === 0) {
            wx.showToast({title: '服务ID无效', icon: 'none'})
            return
        }

        try {
//1、返回当前服务详情及子项
            const data = await req.get('/client/service-type/booking-data', {sid})
            const curType = data && data.serviceType
            const items = (data && data.items) || []// 服务子项

            if (!curType || !curType.name) {
                wx.showToast({title: '未找到该服务', icon: 'none'})
                return
            }
// 2、获取用户可用优惠券
            let mine = []
            try {
                const res = await req.get('/client/coupon/mine/usable', { page: 1, size: 200 })
                mine = (res && res.records) ? res.records : (Array.isArray(res) ? res : [])
            } catch (_) {
            }
            //用户可用优惠券
            const usable = mine || []
// 3、优惠卷索引、id、服务价格
            let couponIndex = 0// 优惠券索引
            let userCouponId = null// 优惠券id
            const price = Number(curType.price || 0)// 服务价格
//4、判断订单价格能否满足优惠卷门槛，只留满足门槛的优惠卷
            const filteredUsable = this.filterCouponsByPrice(usable, price)// 过滤后的优惠券
//5、拼接可用优惠卷下滑列表
            const couponRange = ['不使用优惠券']
                .concat(// 合并优惠券名称列表
                    filteredUsable.map((x) => x.coupon.name)
                )
            if (curType && filteredUsable.length) {
                const hit = filteredUsable[0]// 第一个优惠券
                if (hit) {
                    couponIndex = 1
                    userCouponId = hit.userCoupon.id// 优惠券id
                }
            }
// 6、计算一次支付金额    userCouponId优惠卷ID
            const payAmount = calcPayAmount(curType, userCouponId, filteredUsable, 0)// 0)加购金额
            //赋值Data
            this.setData({
                types: [curType],// 服务列表
                rangeNames: [curType.name],// 服务名称列表
                svcIndex: 0,// 服务索引
                sid: curType.id,// 服务id
                usableCoupons: usable,// 可用优惠券
                filteredCoupons: filteredUsable,// 过滤后的优惠券
                couponRange,// 优惠券名称列表
                couponIndex,// 优惠券索引
                userCouponId,// 优惠券id
                payAmount// 支付金额
            })
            console.log('[预约页] setData完成, types:', this.data.types)
//7、 加载服务子项    map:serviceType:     \        items:
            this.setData(
                {
                    addons: items,
                    selectedAddonMap: {}// 选中的服务子项
                },
//8、二次计算总金额
                () => this.syncPay()
            )
        } catch (err) {
            console.error('[预约页] init失败:', err)
            wx.showToast({title: '加载服务失败', icon: 'none'})
        }
    },


    onPickSvc(e) {
        const idx = Number(e.detail.value)
        const t = this.data.types[idx]
        if (!t) return
        let couponIndex = 0
        let userCouponId = null
        const usable = this.data.usableCoupons// 可用优惠券
        const price = Number(t.price || 0)

        const filteredUsable = this.filterCouponsByPrice(usable, price)// 过滤后的优惠券
        const couponRange = ['不使用优惠券'].concat(filteredUsable.map((x) => x.coupon.name))

        if (filteredUsable.length) {
            const hit = filteredUsable[0]
            if (hit) {
                couponIndex = 1
                userCouponId = hit.userCoupon.id
            }
        }
        /**
         * 设置服务索引、服务ID、优惠券索引、优惠券ID、过滤后的优惠券、优惠券名称列表
         */
        this.setData({
            svcIndex: idx,
            sid: t.id,
            couponIndex,
            userCouponId,
            filteredCoupons: filteredUsable,
            couponRange
        }, () => {
            this.syncPay()
            this.loadAddons(t.id)
        })
    },
    toggleAddon(e) {
        const raw = e.currentTarget.dataset.id
        const id = Number(raw)
        if (!Number.isFinite(id) || id <= 0) return
        const m = {...this.data.selectedAddonMap}
        const key = String(id)
        if (m[key]) delete m[key]
        else m[key] = true
        this.setData({selectedAddonMap: m}, () => this.syncPay())
    },

    onPickCoupon(e) {
        const couponIndex = Number(e.detail.value)// 优惠券索引
        let userCouponId = null// 优惠券id
        if (couponIndex > 0) {
            const x = this.data.filteredCoupons[couponIndex - 1]//过滤后的优惠券
            if (x) userCouponId = x.userCoupon.id// 优惠券id
        }
        this.setData({couponIndex, userCouponId}, () => this.syncPay())
    },
    onDate(e) {
        this.setData({date: e.detail.value})
    },
    onTime(e) {
        this.setData({time: e.detail.value})
    },
    onCity(e) {
        this.setData({serviceCity: e.detail.value})
    },
    onAddr(e) {
        this.setData({serviceAddress: e.detail.value})
    },
    onH(e) {
        this.setData({hospital: e.detail.value})
    },
    onC(e) {
        this.setData({contact: e.detail.value})
    },
    onR(e) {
        this.setData({remark: e.detail.value})
    },
    async submit() {
//
        const t = this.data.types[this.data.svcIndex]
        if (!t || !this.data.sid) {
            wx.showToast({title: '请选择服务', icon: 'none'})
            return
        }
        if (!this.data.date) {
            wx.showToast({title: '请选择日期', icon: 'none'})
            return
        }
        if (!this.data.serviceCity || !String(this.data.serviceCity).trim()) {
            wx.showToast({title: '请填写服务城市', icon: 'none'})
            return
        }
        const duration = Number(t.durationHours || 2) * 60
//1、 获取勾选的附加服务 ID转成数组
        const addonItemIds = Object.keys(this.data.selectedAddonMap || {})
            .map((k) => Number(k))
            .filter((n) => Number.isFinite(n) && n > 0)
//2、再次校验优惠券是否有效  无效/过期/不满足门槛
        let couponId = this.data.userCouponId
        if (couponId) {
            const usable = this.data.usableCoupons || []
            const uc = usable.find(
                (x) => Number(x.userCoupon && x.userCoupon.id) === Number(couponId)
            )
            const baseCents = Math.round(parseYuan(t.price) * 100)
            const minCents = uc && uc.coupon ? Math.round(parseYuan(uc.coupon.minAmount) * 100) : 0
            if (!uc || Number(uc.displayStatus) !== 0 || baseCents < minCents) {
                couponId = null
            }
        }
//3、创建订单
        try {
            const o = await req.post('/client/order/create', {
                serviceTypeId: this.data.sid,
                serviceTime: this.data.date + 'T' + this.data.time + ':00',
                durationMinutes: duration,// 服务时长
                hospitalName: this.data.hospital,
                serviceCity: this.data.serviceCity.trim(),
                serviceAddressDetail: this.data.serviceAddress || '',
                contactPhone: this.data.contact,
                remark: this.data.remark,
                userCouponId: couponId || undefined,
                addonItemIds: addonItemIds.length ? addonItemIds : undefined
            })

//4、进入付款页面
            wx.redirectTo({url: '/pages/order-detail/order-detail?id=' + o.id})
        } catch (_) {
        }
    }
})
