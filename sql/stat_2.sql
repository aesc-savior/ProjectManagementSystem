CREATE TABLE pm_stat_snapshot (
    id INT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL COMMENT '快照名称',
    file_name VARCHAR(255) NOT NULL COMMENT 'Excel文件名',
    file_path VARCHAR(500) NOT NULL COMMENT 'Excel文件绝对路径',
    snapshot_data LONGTEXT COMMENT '快照数据JSON(用于预览)',
    user_id INT NOT NULL COMMENT '创建用户',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag TINYINT DEFAULT 0 COMMENT '删除标记',
    KEY idx_user (user_id),
    KEY idx_del (del_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统计快照表';

CREATE TABLE pm_memo (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT NOT NULL COMMENT '所属用户',
    title VARCHAR(200) NOT NULL COMMENT '备忘录标题',
    content LONGTEXT COMMENT '备忘录内容',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag TINYINT DEFAULT 0 COMMENT '删除标记',
    KEY idx_user (user_id),
    KEY idx_del (del_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个人备忘录表';

CREATE TABLE pm_team_message (
    id INT PRIMARY KEY AUTO_INCREMENT,
    project_id INT NOT NULL COMMENT '所属项目',
    user_id INT NOT NULL COMMENT '留言人',
    title VARCHAR(200) NOT NULL COMMENT '留言标题',
    content LONGTEXT COMMENT '留言内容',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag TINYINT DEFAULT 0 COMMENT '删除标记',
    KEY idx_project (project_id),
    KEY idx_del (del_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='团队留言表';