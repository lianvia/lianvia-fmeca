package com.fmeca.framework.sys.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_dict_data")
public class SysDictData {

    @TableId(type = IdType.ASSIGN_ID)
    private Long dictCode;

    private String dictType;

    private String dictLabel;

    private String dictValue;

    private Integer sort;

    private String status;
}
