package com.fmeca.framework.sys.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 工厂级字典覆盖 */
@Data
@TableName("sys_dict_factory")
public class SysDictFactory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String dictType;

    private String itemValue;

    private String itemLabel;

    private Integer sortNo;

    private Integer enabled;

    private String remark;

    @TableLogic(value = "0", delval = "1")
    private Integer deleted;
}
