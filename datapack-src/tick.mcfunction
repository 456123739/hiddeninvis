execute as @a[tag=!hivisual] run function histest:apply
execute as @a[tag=hivisual] run scoreboard players add @s hiticks 1
execute as @a[tag=hivisual,scores={hiticks=400}] run function histest:invisible
