package com.shixu.common.auth;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.ErrorCode;
import lombok.Data;

/** 当前登录用户（由 AuthInterceptor 解析 token 后从 user 集合读取，保证审核/处罚/角色变更即时生效） */
@Data
public class CurrentUser {

    private String id;
    private String nickname;
    private String role;
    private String realNameStatus;
    private String status;
    private String campus;
    private String school;
    /** 隐私设置：是否公开楼栋（发布物品时未公开则 goods.building 写 null） */
    private Boolean showBuilding;

    public boolean isAdmin() {
        return Constants.ROLE_ADMIN.equals(role);
    }

    public boolean isMerchant() {
        return Constants.ROLE_MERCHANT.equals(role);
    }

    public boolean isStudent() {
        return Constants.ROLE_STUDENT.equals(role);
    }

    public boolean isBanned() {
        return Constants.USER_BANNED.equals(status);
    }

    public boolean isLimited() {
        return Constants.USER_LIMITED.equals(status);
    }

    public boolean isRealNameApproved() {
        return Constants.REALNAME_APPROVED.equals(realNameStatus);
    }

    /**
     * 学生端写操作（发布/编辑/上下架物品、发起预约、发布求购、提交评价等）：
     * 学生（STUDENT）与服务商账号（MERCHANT）都可以使用学生端全部功能，要求已实名且账号未被限制；
     * 管理员（ADMIN）只能浏览闲置广场 + 使用管理后台，不能执行学生端操作。
     */
    public CurrentUser requireRealNameUser() {
        if (isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, "管理员账号只能浏览闲置广场，不能执行该操作");
        }
        if (isLimited()) {
            throw new BizException(ErrorCode.ACCOUNT_RESTRICTED, "账号已被限制，暂不能执行该操作");
        }
        if (!isRealNameApproved()) {
            throw new BizException(ErrorCode.NOT_REAL_NAME, "请先完成实名认证");
        }
        return this;
    }

    /** 仅学生 / 服务商账号可用（收藏、聊天、举报等）：管理员只能浏览闲置广场，不能使用这些功能 */
    public CurrentUser requireNotAdmin() {
        if (isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, "管理员账号只能浏览闲置广场，不能执行该操作");
        }
        return this;
    }

    public CurrentUser requireAdmin() {
        if (!isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可访问");
        }
        return this;
    }

    public CurrentUser requireMerchant() {
        if (!isMerchant()) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅服务商可执行该操作");
        }
        if (isLimited()) {
            throw new BizException(ErrorCode.ACCOUNT_RESTRICTED, "账号已被限制，暂不能执行该操作");
        }
        return this;
    }
}
