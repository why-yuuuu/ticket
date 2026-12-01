package com.curtain.ticket.coupon;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.curtain.ticket.admin.CinemaAdminMapper;
import com.curtain.ticket.catalog.Cinema;
import com.curtain.ticket.catalog.CinemaMapper;
import com.curtain.ticket.common.api.BusinessException;
import com.curtain.ticket.scheduling.Screening;
import com.curtain.ticket.scheduling.ScreeningMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CouponService {

    private static final DefaultRedisScript<Long> CLAIM_SCRIPT = new DefaultRedisScript<>(
            """
            local stock = tonumber(redis.call('GET', KEYS[1]) or '-1')
            if stock <= 0 then
                return 1
            end
            if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
                return 2
            end
            redis.call('DECR', KEYS[1])
            redis.call('SADD', KEYS[2], ARGV[1])
            return 0
            """,
            Long.class);

    private final CouponTemplateMapper templateMapper;
    private final CouponClaimMapper claimMapper;
    private final CinemaMapper cinemaMapper;
    private final ScreeningMapper screeningMapper;
    private final CinemaAdminMapper cinemaAdminMapper;
    private final StringRedisTemplate redis;

    public CouponService(
            CouponTemplateMapper templateMapper,
            CouponClaimMapper claimMapper,
            CinemaMapper cinemaMapper,
            ScreeningMapper screeningMapper,
            CinemaAdminMapper cinemaAdminMapper,
            StringRedisTemplate redis) {
        this.templateMapper = templateMapper;
        this.claimMapper = claimMapper;
        this.cinemaMapper = cinemaMapper;
        this.screeningMapper = screeningMapper;
        this.cinemaAdminMapper = cinemaAdminMapper;
        this.redis = redis;
    }

    @Transactional(readOnly = true)
    public List<CouponOfferView> offers(Long cinemaId, String cityCode) {
        LocalDateTime now = LocalDateTime.now();
        List<Long> cityCinemaIds = cityCode == null || cityCode.isBlank()
                ? List.of()
                : cinemaMapper.selectList(
                        Wrappers.<Cinema>lambdaQuery()
                                .eq(Cinema::getCityCode, cityCode)
                                .eq(Cinema::getStatus, "ACTIVE"))
                        .stream().map(Cinema::id).toList();
        if (cityCode != null && !cityCode.isBlank() && cityCinemaIds.isEmpty()) {
            return List.of();
        }
        if (cinemaId != null && cityCode != null && !cityCode.isBlank()
                && !cityCinemaIds.contains(cinemaId)) {
            return List.of();
        }
        List<CouponTemplate> templates = templateMapper.selectList(
                Wrappers.<CouponTemplate>lambdaQuery()
                        .eq(CouponTemplate::getStatus, "ACTIVE")
                        .eq(cinemaId != null, CouponTemplate::getCinemaId, cinemaId)
                        .in(cityCode != null && !cityCode.isBlank(), CouponTemplate::getCinemaId,
                                cityCinemaIds)
                        .le(CouponTemplate::getStartsAt, now)
                        .gt(CouponTemplate::getEndsAt, now)
                        .gt(CouponTemplate::getRemainingStock, 0)
                        .orderByAsc(CouponTemplate::getEndsAt)
                        .orderByAsc(CouponTemplate::getId));
        return templates.stream().map(template -> view(template, now)).toList();
    }

    @Transactional
    public CouponClaimView claim(long userId, long templateId) {
        CouponTemplate template = templateMapper.selectById(templateId);
        if (template == null) {
            throw BusinessException.notFound("COUPON_NOT_FOUND", "优惠券不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!CouponRules.templateUsable(template.status(), template.startsAt(), template.endsAt(), now)) {
            throw BusinessException.conflict("COUPON_NOT_ACTIVE", "优惠券当前不可领取");
        }

        CouponClaim existing = claimMapper.selectOne(
                Wrappers.<CouponClaim>lambdaQuery()
                        .eq(CouponClaim::getUserId, userId)
                        .eq(CouponClaim::getCouponTemplateId, templateId));
        if (existing != null) {
            throw BusinessException.conflict("COUPON_ALREADY_CLAIMED", "你已经领取过这张券");
        }

        String stockKey = "coupon:stock:" + templateId;
        String claimersKey = "coupon:claimers:" + templateId;
        synchronizeStockKey(template);
        Long result = redis.execute(
                CLAIM_SCRIPT, List.of(stockKey, claimersKey), String.valueOf(userId));
        if (result == null) {
            throw new IllegalStateException("Coupon claim script returned no result");
        }
        if (result == 1L) {
            throw BusinessException.conflict("COUPON_SOLD_OUT", "这张券已经抢光了");
        }
        if (result == 2L) {
            throw BusinessException.conflict("COUPON_ALREADY_CLAIMED", "你已经领取过这张券");
        }

        boolean stockDecreased = false;
        try {
            if (templateMapper.decreaseStock(templateId) != 1) {
                throw BusinessException.conflict("COUPON_SOLD_OUT", "这张券已经抢光了");
            }
            stockDecreased = true;
            CouponClaim claim = new CouponClaim(
                    null, templateId, userId, "AVAILABLE", now, null, now);
            claimMapper.insert(claim);
            return new CouponClaimView(claim.id(), templateId, template.cinemaId(), template.name(),
                    template.discountAmount(), template.minSpend(), "AVAILABLE",
                    template.endsAt().toString());
        } catch (RuntimeException ex) {
            compensateRedisClaim(stockKey, claimersKey, userId, template);
            if (stockDecreased) {
                templateMapper.restoreStock(templateId);
            }
            if (ex instanceof DuplicateKeyException) {
                throw BusinessException.conflict("COUPON_ALREADY_CLAIMED", "你已经领取过这张券");
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<MyCouponView> mine(long userId) {
        LocalDateTime now = LocalDateTime.now();
        return claimMapper.selectList(
                        Wrappers.<CouponClaim>lambdaQuery()
                                .eq(CouponClaim::getUserId, userId)
                                .orderByDesc(CouponClaim::getId))
                .stream()
                .map(claim -> {
                    CouponTemplate template = templateMapper.selectById(claim.couponTemplateId());
                    String status = claim.status();
                    if ("AVAILABLE".equals(status) && now.isAfter(template.endsAt())) {
                        status = "EXPIRED";
                    }
                    Cinema cinema = cinemaMapper.selectById(template.cinemaId());
                    return new MyCouponView(claim.id(), template.id(), template.cinemaId(),
                            template.name(), cinema == null ? null : cinema.name(),
                            template.discountAmount(),
                            template.minSpend(), status, template.endsAt().toString());
                }).toList();
    }

    @Transactional(readOnly = true)
    public List<MyCouponView> availableForCinema(long userId, long cinemaId) {
        LocalDateTime now = LocalDateTime.now();
        return mine(userId).stream()
                .filter(coupon -> "AVAILABLE".equals(coupon.status()))
                .filter(coupon -> {
                    CouponTemplate template = templateMapper.selectById(coupon.templateId());
                    return template != null
                            && template.cinemaId().equals(cinemaId)
                            && template.endsAt().isAfter(now);
                })
                .toList();
    }

    public CouponApplication lockForOrder(long userId, Long claimId, long screeningId, int originalAmount) {
        if (claimId == null) {
            return new CouponApplication(null, 0);
        }
        CouponClaim claim = claimMapper.selectOne(
                Wrappers.<CouponClaim>lambdaQuery()
                        .eq(CouponClaim::getId, claimId)
                        .eq(CouponClaim::getUserId, userId));
        if (claim == null) {
            throw BusinessException.notFound("COUPON_CLAIM_NOT_FOUND", "优惠券不存在");
        }
        if (!"AVAILABLE".equals(claim.status())) {
            throw BusinessException.conflict("COUPON_NOT_AVAILABLE", "优惠券当前不可使用");
        }
        CouponTemplate template = templateMapper.selectById(claim.couponTemplateId());
        Screening screening = screeningMapper.selectById(screeningId);
        if (template == null || screening == null) {
            throw BusinessException.notFound("COUPON_NOT_FOUND", "优惠券信息不存在");
        }
        if (!template.cinemaId().equals(screening.cinemaId())) {
            throw BusinessException.badRequest("COUPON_WRONG_CINEMA", "该券不适用于当前影院");
        }
        if (!CouponRules.templateUsable(template.status(), template.startsAt(), template.endsAt(),
                LocalDateTime.now())) {
            throw BusinessException.conflict("COUPON_EXPIRED", "优惠券已失效");
        }
        if (!CouponRules.meetsMinimum(originalAmount, template.minSpend())) {
            throw BusinessException.badRequest("COUPON_MIN_SPEND", "订单金额未达到用券门槛");
        }
        if (claimMapper.lock(claim.id(), userId) != 1) {
            throw BusinessException.conflict("COUPON_NOT_AVAILABLE", "优惠券已被占用");
        }
        int payable = CouponRules.payableAmount(originalAmount, template.discountAmount());
        return new CouponApplication(claim.id(), originalAmount - payable);
    }

    public void markUsed(long userId, Long claimId) {
        if (claimId != null && claimMapper.markUsed(claimId, userId, LocalDateTime.now()) != 1) {
            throw BusinessException.conflict("COUPON_STATE_CHANGED", "优惠券状态已变化");
        }
    }

    public void release(long userId, Long claimId) {
        if (claimId != null) {
            claimMapper.unlock(claimId, userId);
        }
    }

    public void restoreAfterRefund(long userId, Long claimId) {
        if (claimId != null && claimMapper.restoreAfterRefund(claimId, userId) != 1) {
            throw BusinessException.conflict("COUPON_REFUND_STATE_CHANGED", "优惠券状态已变化");
        }
    }

    @Transactional(readOnly = true)
    public List<CouponTemplateView> adminTemplates(long cinemaId) {
        assertScope(cinemaId);
        return templateMapper.selectList(
                        Wrappers.<CouponTemplate>lambdaQuery()
                                .eq(CouponTemplate::getCinemaId, cinemaId)
                                .orderByDesc(CouponTemplate::getId))
                .stream()
                .map(template -> new CouponTemplateView(template.id(), template.name(),
                        template.discountAmount(), template.minSpend(), template.totalStock(),
                        template.remainingStock(), template.startsAt().toString(),
                        template.endsAt().toString(), template.status()))
                .toList();
    }

    @Transactional
    public CouponTemplateView createTemplate(
            long userId,
            long cinemaId,
            String name,
            int discountAmount,
            int minSpend,
            int totalStock,
            LocalDateTime startsAt,
            LocalDateTime endsAt) {
        assertScope(cinemaId);
        if (name == null || name.isBlank()) {
            throw BusinessException.badRequest("COUPON_NAME_REQUIRED", "请填写优惠券名称");
        }
        if (discountAmount <= 0 || minSpend < 0 || totalStock <= 0) {
            throw BusinessException.badRequest("COUPON_PARAMETER_INVALID", "券面额、门槛和库存必须有效");
        }
        if (!endsAt.isAfter(startsAt) || !endsAt.isAfter(LocalDateTime.now())) {
            throw BusinessException.badRequest("COUPON_TIME_INVALID", "结束时间必须晚于开始时间和当前时间");
        }
        Cinema cinema = cinemaMapper.selectById(cinemaId);
        if (cinema == null || !"ACTIVE".equals(cinema.status())) {
            throw BusinessException.notFound("CINEMA_NOT_FOUND", "影院不存在");
        }
        CouponTemplate template = new CouponTemplate(null, cinemaId, name.trim(), discountAmount,
                minSpend, totalStock, totalStock, startsAt, endsAt, "ACTIVE",
                userId, null, null);
        templateMapper.insert(template);
        synchronizeStockKey(template);
        return new CouponTemplateView(template.id(), template.name(), template.discountAmount(),
                template.minSpend(), template.totalStock(), template.remainingStock(),
                template.startsAt().toString(), template.endsAt().toString(), template.status());
    }

    private CouponOfferView view(CouponTemplate template, LocalDateTime now) {
        Cinema cinema = cinemaMapper.selectById(template.cinemaId());
        return new CouponOfferView(template.id(), template.cinemaId(),
                cinema == null ? null : cinema.name(), template.name(), template.discountAmount(),
                template.minSpend(), template.remainingStock(), template.endsAt().toString());
    }

    private void synchronizeStockKey(CouponTemplate template) {
        String key = "coupon:stock:" + template.id();
        if (Boolean.FALSE.equals(redis.hasKey(key))) {
            try {
                redis.opsForValue().setIfAbsent(key, String.valueOf(template.remainingStock()));
            } catch (RuntimeException ex) {
                throw BusinessException.conflict("COUPON_SERVICE_BUSY", "领券服务暂时不可用，请稍后重试");
            }
        }
    }

    private void compensateRedisClaim(
            String stockKey,
            String claimersKey,
            long userId,
            CouponTemplate template) {
        try {
            redis.execute(
                    new DefaultRedisScript<>(
                            """
                            redis.call('INCR', KEYS[1])
                            redis.call('SREM', KEYS[2], ARGV[1])
                            return 1
                            """,
                            Long.class),
                    List.of(stockKey, claimersKey),
                    String.valueOf(userId));
        } catch (RuntimeException ignored) {
            // MySQL remains authoritative; the next stock synchronization repairs the key.
        }
    }

    private void assertScope(long cinemaId) {
        long userId = com.curtain.ticket.security.CurrentUser.id();
        Integer mapped = cinemaAdminMapper.countForUserAndCinema(userId, cinemaId);
        if (mapped == null || mapped == 0) {
            throw BusinessException.forbidden("CINEMA_SCOPE_DENIED", "无权管理该影院的优惠券");
        }
    }

    public record CouponOfferView(
            long id,
            long cinemaId,
            String cinemaName,
            String name,
            int discountAmount,
            int minSpend,
            int remainingStock,
            String endsAt) {
    }

    public record CouponClaimView(
            long claimId,
            long templateId,
            long cinemaId,
            String name,
            int discountAmount,
            int minSpend,
            String status,
            String endsAt) {
    }

    public record MyCouponView(
            long claimId,
            long templateId,
            long cinemaId,
            String name,
            String cinemaName,
            int discountAmount,
            int minSpend,
            String status,
            String endsAt) {
    }

    public record CouponTemplateView(
            long id,
            String name,
            int discountAmount,
            int minSpend,
            int totalStock,
            int remainingStock,
            String startsAt,
            String endsAt,
            String status) {
    }

    public record CouponApplication(Long claimId, int discountAmount) {
    }
}
