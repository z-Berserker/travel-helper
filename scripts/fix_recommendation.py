import pymysql

conn = pymysql.connect(
    host='localhost',
    user='root',
    password='123456',
    database='wenlv_tourism',
    charset='utf8mb4'
)
cursor = conn.cursor()

# 更新recommendation字段
sql1 = "UPDATE crowd_forecast SET recommendation = %s WHERE best_hour_start = 8 AND best_hour_end = 10"
cursor.execute(sql1, ('建议在上午8:00-10:00到达，避开10:00-14:00高峰时段，预计游览2-3小时',))

sql2 = "UPDATE crowd_forecast SET recommendation = %s WHERE best_hour_start = 9 AND best_hour_end = 11"
cursor.execute(sql2, ('全天人流适中，建议上午游览体验更佳，预计游览2-3小时',))

conn.commit()
print(f"更新行数: {cursor.rowcount}")

# 验证
cursor.execute('SELECT id, recommendation FROM crowd_forecast LIMIT 5')
for row in cursor.fetchall():
    print(f"  {row[0]}: {row[1]}")

conn.close()
print("完成!")
