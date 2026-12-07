# -*- coding: utf-8 -*-
"""用 sqlparse 验证 SQL 文件可解析，并检查关键结构。"""
import sqlparse
import sys

for fn in sys.argv[1:]:
    sql = open(fn, encoding='utf-8').read()
    # 解析全部语句
    stmts = sqlparse.parse(sql)
    print('%s: 解析出 %d 个语句' % (fn, len(stmts)))
    # 检查每个语句类型
    insert_count = 0
    use_count = 0
    for st in stmts:
        t = st.get_type()
        if t == 'INSERT':
            insert_count += 1
        elif t == 'UNKNOWN':
            # USE 语句常被识别为 UNKNOWN
            s = str(st).strip().upper()
            if s.startswith('USE '):
                use_count += 1
    print('  INSERT 语句: %d, USE 语句: %d' % (insert_count, use_count))
    # 检查是否有未闭合的括号
    depth = 0
    in_q = False
    prev = ''
    for ch in sql:
        if ch == "'" and prev != '\\':
            in_q = not in_q
        if not in_q:
            if ch == '(':
                depth += 1
            elif ch == ')':
                depth -= 1
    print('  最终括号深度: %d (应为 0), 引号未闭合: %s' % (depth, in_q))
    if depth != 0 or in_q:
        print('  !!! 语法错误')
        sys.exit(1)
print('所有文件语法校验通过')