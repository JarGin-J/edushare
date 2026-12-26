package com.edushare.note.service;

/** B 端校园帖审核服务 */
public interface CampusPostService {
    void auditPost(Long operatorId, Long postId, String decision);
}
