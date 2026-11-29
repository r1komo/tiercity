import re,os
src='src/main/java/com/example/tiercity/'
shared=["CityLayout","DistrictLayout","FacilityLayout","Fixtures","Landmarks","StartComplex","TemplateSites","TierCityConfig"]
need=set()
for n in shared:
    need|=set(re.findall(r'Blocks\.([A-Z_][A-Z0-9_]*)',open(src+n+'.java',encoding='utf-8').read()))
p='tools/harness/stubs/net/minecraft/world/level/block/Blocks.java'
s=open(p,encoding='utf-8').read()
have=set(re.findall(r'public static final Block ([A-Z0-9_]+)=',s))
add=sorted(need-have)
if add:
    s=s.rstrip().rstrip('}')+''.join('  public static final Block %s=new Block("%s");\n'%(a,a) for a in add)+'}\n'
    open(p,'w',encoding='utf-8').write(s)
print('added',add)
