# -*- coding: utf-8 -*-
"""静态校验 SQL 文件：每行数据值数量必须为 18，单引号必须成对。"""
import sys

def count_top_level_commas(s):
    depth = 0
    cnt = 0
    in_q = False
    prev = ''
    for ch in s:
        if ch == "'" and prev != '\\':
            in_q = not in_q
        if not in_q:
            if ch == '(':
                depth += 1
            elif ch == ')':
                depth -= 1
            elif ch == ',' and depth == 1:
                cnt += 1
        prev = ch
    return cnt, in_q

for fn in sys.argv[1:]:
    lines = open(fn, encoding='utf-8').read().split('\n')
    rows = [l for l in lines if l.strip().startswith('(')]
    bad = 0
    unbalanced = 0
    for i, l in enumerate(rows):
        s = l.strip().rstrip(',').rstrip(';')
        cnt, in_q = count_top_level_commas(s)
        if cnt + 1 != 18:
            bad += 1
            if bad <= 3:
                print('  BAD col count row %d: values=%d : %s' % (i + 1, cnt + 1, s[:80]))
        if in_q:
            unbalanced += 1
            if unbalanced <= 3:
                print('  UNBALANCED quote row %d: %s' % (i + 1, s[:80]))
    print('%s: rows=%d bad_cols=%d unbalanced_quotes=%d' % (fn, len(rows), bad, unbalanced))