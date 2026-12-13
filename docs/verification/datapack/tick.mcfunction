execute as @a[tag=!hivisual] run function histest:apply
execute as @a[tag=hivisual] run scoreboard players add @s hiticks 1
execute as @a[tag=hivisual,scores={hiticks=..399}] at @s run particle minecraft:witch ~ ~1 ~ 0.3 0.6 0.3 0 20
execute as @a[tag=hivisual,scores={hiticks=400}] run damage @s 1 minecraft:magic
