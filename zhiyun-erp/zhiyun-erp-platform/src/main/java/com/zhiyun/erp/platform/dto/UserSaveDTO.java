package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 用户新增 / 修改入参。
 * 新增时不传 id；修改时 id 必传。
 * 新增或重置密码时 password 必填；普通修改不传 password。
 */
@Data
public class UserSaveDTO {

    /** 主键：新增时不传，修改时必传 */
    private Long id;

    /** 登录名，全局唯一。新增时必填，修改时不传则保留原值 */
    @Size(max = 64, message = "登录名长度不能超过 64 个字符")
    private String username;

    /** 密码：新增 / 重置密码时必填，普通修改不传则不更新 */
    @Size(max = 128, message = "密码长度不能超过 128 个字符")
    private String password;

    /** 昵称 */
    @NotBlank(message = "昵称不能为空")
    @Size(max = 64, message = "昵称长度不能超过 64 个字符")
    private String nickname;

    /** 部门 ID */
    private Long deptId;

    /** 邮箱 */
    @Size(max = 128, message = "邮箱长度不能超过 128 个字符")
    private String email;

    /** 手机号 */
    @Size(max = 32, message = "手机号长度不能超过 32 个字符")
    private String phone;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 备注 */
    @Size(max = 255, message = "备注长度不能超过 255 个字符")
    private String remark;

    /** 角色 ID 数组 */
    private List<Long> roleIds;
}
