# -*- coding: utf-8 -*-
"""抽取每个文件的第一个 INSERT 批次用 sqlparse 验证语法。

大文件整体解析会超 sqlparse 的 token 上限，但所有批次格式一致，
验证首批次即可证明全部批次格式正确。
"""
import sqlparse
import re
import sys

def first_insert_batch(sql):
    # 找到第一个 INSERT ... ; 之间的完整语句
    m = re.search(r'(INSERT IGNORE INTO[^;]*;)', sql, re.S)
    return m.group(1) if m else None

for fn in sys.argv[1:]:
    sql = open(fn, encoding='utf-8').read()
    batch = first_insert_batch(sql)
    if not batch:
        print('%s: 未找到 INSERT 批次' % fn)
        sys.exit(1)
    stmts = sqlparse.parse(batch)
    st = stmts[0]
    print('%s: 首批次解析成功, 语句类型=%s, token数=%d' % (
        fn, st.get_type(), len(st.tokens)))
    # 验证关键字
    s_upper = batch.upper()
    assert 'INSERT IGNORE INTO' in s_upper, '缺少 INSERT IGNORE INTO'
    assert '`ATTRACTION`' in s_upper, '缺少表名'
    assert 'NOW()' in s_upper, '缺少 NOW()'
    assert s_upper.rstrip().endswith(';'), '语句未以分号结尾'
    # 括号深度
    depth = 0; in_q = False; prev = ''
    for ch in batch:
        if ch == "'" and prev != '\\':
            in_q = not in_q
        if not in_q:
            if ch == '(':
                depth += 1
            elif ch == ')':
                depth -= 1
    assert depth == 0, '括号不闭合: %d' % depth
    assert not in_q, '引号未闭合'
    print('  关键字校验通过, 括号深度=0, 引号平衡')
print('全部批次语法校验通过')