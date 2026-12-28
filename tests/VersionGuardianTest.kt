package com.ryuzaofficialscriptml
fun main() {
    val p = VersionGuardian(97,97,"2.5.47","",false,"",true,setOf(95L))
    check(p.restriction(96)=="update")
    check(p.restriction(97)==null)
    check(p.restriction(98)==null)
    check(p.copy(minimum=0).restriction(95)=="update")
    check(p.copy(minimum=0).restriction(96)==null)
    check(p.copy(maintenance=true).restriction(97)=="maintenance")
    check(VersionGuardian.parseBlacklist("94,95,95")==setOf(94L,95L))
    check(VersionGuardian.parseBlacklist("").isEmpty())
    for (s in listOf("0","-1","abc","1,","9999999")) check(runCatching { VersionGuardian.parseBlacklist(s) }.isFailure)
    println("VersionGuardian: 13 checks passed")
}
